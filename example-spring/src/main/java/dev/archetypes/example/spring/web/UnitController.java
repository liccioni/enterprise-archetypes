package dev.archetypes.example.spring.web;

import dev.archetypes.example.persistence.money.CurrencyRegistry;
import dev.archetypes.example.persistence.web.MoneyView;
import dev.archetypes.example.persistence.web.Requests;
import dev.archetypes.example.spring.quantity.Decimals;
import dev.archetypes.example.spring.quantity.JpaUnitConverter;
import dev.archetypes.example.spring.quantity.UnitRegistry;
import dev.archetypes.money.CostPerUnit;
import dev.archetypes.money.Money;
import dev.archetypes.quantity.Quantity;
import dev.archetypes.quantity.RoundingPolicy;
import dev.archetypes.quantity.RoundingStrategy;
import dev.archetypes.quantity.StandardConversion;
import dev.archetypes.quantity.SystemOfUnits;
import dev.archetypes.quantity.Unit;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.net.URI;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Units, derived units, standard conversions and converting a quantity (Phase 18b, ch 10), the seven rounding
 * strategies (§11.7.3), and money divided by a quantity (Table 11.5). A unit is written and answered by reference (see
 * {@link UnitRegistry}).
 */
@RestController
@RequestMapping("/api")
class UnitController {

    /**
     * A unit: the reference that names it, the library's name and symbol for it ({@code display}, the name when it has
     * no symbol), its definition and system of units.
     */
    record UnitView(String symbol, String name, String display, String definition, String system) {

        static UnitView of(Unit unit, UnitRegistry units) {
            SystemOfUnits system = unit.systemOfUnits();
            return new UnitView(units.referenceOf(unit), unit.name(),
                    unit.symbol() == null ? unit.name() : unit.symbol(), unit.definition(),
                    system == null ? null : system.nameOfSystem());
        }
    }

    record NewUnit(String name, String symbol, String definition) {}

    record ConversionView(UnitView source, UnitView target, String factor) {}

    record NewConversion(String source, String target, BigDecimal factor) {}

    record QuantityView(String amount, String unit) {

        static QuantityView of(Quantity quantity, UnitRegistry units) {
            return new QuantityView(plain(quantity.amount()), units.referenceOf(quantity.metric()));
        }
    }

    record ConvertedView(QuantityView quantity, QuantityView converted, String factor) {}

    record RoundedView(String amount, String strategy, String rounded) {}

    record CostPerUnitView(MoneyView cost, UnitView unit, String text) {}

    private final UnitRegistry units;
    private final JpaUnitConverter conversions;
    private final CurrencyRegistry currencies;

    UnitController(UnitRegistry units, JpaUnitConverter conversions, CurrencyRegistry currencies) {
        this.units = units;
        this.conversions = conversions;
        this.currencies = currencies;
    }

    UnitView view(Unit unit) {
        return UnitView.of(unit, units);
    }

    QuantityView view(Quantity quantity) {
        return QuantityView.of(quantity, units);
    }

    static String plain(BigDecimal value) {
        return Decimals.read(value).toPlainString();
    }

    @GetMapping("/units")
    List<UnitView> units() {
        return units.all().stream().map(this::view).toList();
    }

    @PostMapping("/units")
    ResponseEntity<UnitView> addUnit(@RequestBody NewUnit request) {
        Requests.required(request.name(), "name");
        Requests.required(request.symbol(), "symbol");
        try {
            return ResponseEntity.created(URI.create("/api/units"))
                    .body(view(units.add(request.name(), request.symbol(), request.definition())));
        } catch (IllegalArgumentException refused) {
            if (refused.getMessage().contains("already exists")) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, refused.getMessage(), refused);
            }
            throw refused;
        }
    }

    /** A unit reference as the library sees it, for derived units in particular. */
    @GetMapping("/units/describe")
    UnitView describe(@RequestParam String unit) {
        return view(units.unit(unit));
    }

    @GetMapping("/unit-conversions")
    List<ConversionView> conversions() {
        return conversions.conversions().stream().map(this::view).toList();
    }

    ConversionView view(StandardConversion conversion) {
        return new ConversionView(view(conversion.source()), view(conversion.target()),
                plain(conversion.conversionFactor()));
    }

    @PostMapping("/unit-conversions")
    ResponseEntity<ConversionView> addConversion(@RequestBody NewConversion request) {
        Unit source = units.unit(request.source());
        Unit target = units.unit(request.target());
        BigDecimal factor = Requests.required(request.factor(), "factor");
        StandardConversion conversion;
        try {
            conversion = conversions.add(source, target, factor);
        } catch (IllegalArgumentException refused) {
            if (refused.getMessage().startsWith("two conversions")) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, refused.getMessage(), refused);
            }
            throw refused;
        }
        return ResponseEntity.created(URI.create("/api/unit-conversions")).body(view(conversion));
    }

    /** {@code amount} of {@code from} in {@code to}, along a stored conversion. */
    @GetMapping("/quantities/convert")
    ConvertedView convert(@RequestParam BigDecimal amount, @RequestParam String from, @RequestParam String to) {
        Requests.decimal(amount, "amount");
        Unit source = units.unit(from);
        Unit target = units.unit(to);
        try {
            Quantity converted = conversions.convert(new Quantity(amount, source), target);
            BigDecimal factor = conversions.convert(new Quantity(BigDecimal.ONE, source), target).amount();
            return new ConvertedView(view(new Quantity(amount, source)), view(converted), plain(factor));
        } catch (NoSuchElementException none) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "no conversion from " + from + " to " + to, none);
        }
    }

    /** {@code amount} rounded with {@code strategy} and what it needs: digits (and a rounding digit), or a step. */
    @GetMapping("/rounding")
    RoundedView round(@RequestParam BigDecimal amount, @RequestParam String strategy,
            @RequestParam(required = false) Integer digits, @RequestParam(required = false) Integer roundingDigit,
            @RequestParam(required = false) BigDecimal step) {
        Requests.decimal(amount, "amount");
        Requests.decimal(step, "step");
        if (digits != null && (digits > Requests.MAX_DIGITS || digits < -Requests.MAX_DIGITS)) {
            throw new IllegalArgumentException("digits is at most " + Requests.MAX_DIGITS + " either way: " + digits);
        }
        RoundingPolicy policy = new RoundingPolicy(RoundingStrategy.valueOf(strategy), digits, roundingDigit, step);
        return new RoundedView(amount.toPlainString(), strategy, plain(policy.apply(amount)));
    }

    /** {@code amount} of {@code currency} divided by {@code quantity} of {@code unit}. */
    @GetMapping("/cost-per-unit")
    CostPerUnitView costPerUnit(@RequestParam BigDecimal amount, @RequestParam String currency,
            @RequestParam BigDecimal quantity, @RequestParam String unit) {
        Requests.decimal(amount, "amount");
        Requests.decimal(quantity, "quantity");
        Money money = new Money(amount, Requests.currency(currencies, currency));
        Quantity per = new Quantity(quantity, units.unit(unit));
        if (quantity.signum() == 0) {
            throw new IllegalArgumentException("money can't be divided by a zero quantity");
        }
        return view(money.divide(per));
    }

    CostPerUnitView view(CostPerUnit cost) {
        return new CostPerUnitView(MoneyView.of(cost.cost()), view(cost.unit()), text(cost, units));
    }

    /**
     * A cost per unit as people say it, e.g. "£3.00 per m". A rate that rounds to zero in the currency's minor unit
     * but isn't zero shows two significant digits instead, e.g. "£0.0033 per kg".
     */
    static String text(CostPerUnit cost, UnitRegistry units) {
        Money money = cost.cost();
        String shown = OrderHistory.money(money);
        int digits = String.valueOf(money.currency().ratioOfMinorUnitToMajorUnit()).length() - 1;
        if (money.amount().signum() != 0 && money.amount().setScale(digits, RoundingMode.HALF_UP).signum() == 0) {
            shown = money.currency().symbol()
                    + money.amount().round(new MathContext(2, RoundingMode.HALF_UP)).stripTrailingZeros().toPlainString();
        }
        return shown + " per " + units.referenceOf(cost.unit());
    }
}

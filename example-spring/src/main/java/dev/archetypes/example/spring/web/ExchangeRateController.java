package dev.archetypes.example.spring.web;

import dev.archetypes.common.ValidityPeriod;
import dev.archetypes.example.spring.money.CurrencyRegistry;
import dev.archetypes.money.Currency;
import dev.archetypes.money.CurrencyConverter;
import dev.archetypes.money.ExchangeRate;
import dev.archetypes.money.ExchangeRateType;
import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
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
 * Currencies, exchange rate types and exchange rates (§11.8), and conversions at a stored rate (Phase 18a). A rate
 * that would overlap another of the same pair and type conflicts with what is stored, so it is a 409; other refusals
 * of a rate are bad requests.
 */
@RestController
@RequestMapping("/api")
class ExchangeRateController {

    /** A registered currency: its code, name, symbols and how many minor units make one major unit. */
    record CurrencyView(String code, String name, String symbol, String minorUnitSymbol, String ratio) {

        static CurrencyView of(Currency currency) {
            return new CurrencyView(currency.alphabeticCode(), currency.name(), currency.majorUnitSymbol(),
                    currency.minorUnitSymbol(), currency.ratioOfMinorUnitToMajorUnit().toPlainString());
        }
    }

    record NewExchangeRateType(String identifier, String description, Instant validFrom, Instant validTo) {}

    record ExchangeRateTypeView(String identifier, String description, Instant validFrom, Instant validTo) {

        static ExchangeRateTypeView of(ExchangeRateType type) {
            return new ExchangeRateTypeView(type.identifier(), type.description(), type.validity().validFrom(),
                    type.validity().validTo());
        }
    }

    record NewExchangeRate(String from, String to, BigDecimal rate, Instant validFrom, Instant validTo, String type) {}

    /** A rate as the API shows it: the rate as given, without trailing zeros. */
    record ExchangeRateView(String from, String to, String rate, Instant validFrom, Instant validTo, String type) {

        static ExchangeRateView of(ExchangeRate rate) {
            return new ExchangeRateView(rate.fromCurrency().alphabeticCode(), rate.toCurrency().alphabeticCode(),
                    rate.rate().toPlainString(), rate.validity().validFrom(), rate.validity().validTo(),
                    rate.rateType());
        }
    }

    /** An amount, what it comes to in another currency, and the rate used. */
    record ConversionView(MoneyView amount, MoneyView converted, ExchangeRateView rate) {}

    private static final Comparator<ExchangeRate> NEWEST_FIRST = Comparator.comparing(
            (ExchangeRate rate) -> rate.validity().validFrom(), Comparator.nullsFirst(Comparator.naturalOrder()))
            .reversed();

    private final CurrencyConverter converter;
    private final CurrencyRegistry currencies;

    ExchangeRateController(CurrencyConverter converter, CurrencyRegistry currencies) {
        this.converter = converter;
        this.currencies = currencies;
    }

    @GetMapping("/currencies")
    List<CurrencyView> currencies() {
        return currencies.all().stream().map(CurrencyView::of).toList();
    }

    @GetMapping("/exchange-rate-types")
    List<ExchangeRateTypeView> types() {
        return converter.exchangeRateTypes().stream().map(ExchangeRateTypeView::of).toList();
    }

    @PostMapping("/exchange-rate-types")
    ResponseEntity<ExchangeRateTypeView> addType(@RequestBody NewExchangeRateType request) {
        String identifier = Requests.required(request.identifier(), "identifier");
        if (converter.findExchangeRateType(identifier).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "an exchange rate type " + identifier
                    + " is already kept");
        }
        ExchangeRateType type = new ExchangeRateType(identifier, request.description(),
                new ValidityPeriod(request.validFrom(), request.validTo()), List.of());
        converter.addExchangeRateType(type);
        return ResponseEntity.created(URI.create("/api/exchange-rate-types/" + identifier))
                .body(ExchangeRateTypeView.of(type));
    }

    /** The rates, optionally of one pair or one type, newest validity first. */
    @GetMapping("/exchange-rates")
    List<ExchangeRateView> rates(@RequestParam(required = false) String from,
            @RequestParam(required = false) String to, @RequestParam(required = false) String type) {
        List<Currency> all = currencies.all();
        List<Currency> froms = from == null ? all : List.of(Requests.currency(currencies, from));
        List<Currency> tos = to == null ? all : List.of(Requests.currency(currencies, to));
        Stream<String> types = type == null
                ? Stream.concat(Stream.of((String) null),
                        converter.exchangeRateTypes().stream().map(ExchangeRateType::identifier))
                : Stream.of(type);
        List<String> typeIds = types.toList();
        return froms.stream()
                .flatMap(f -> tos.stream().filter(t -> !t.equals(f)).flatMap(t -> typeIds.stream()
                        .flatMap(id -> converter.exchangeRates(f, t, id, ValidityPeriod.ALWAYS).stream())))
                .sorted(NEWEST_FIRST).map(ExchangeRateView::of).toList();
    }

    @PostMapping("/exchange-rates")
    ResponseEntity<ExchangeRateView> addRate(@RequestBody NewExchangeRate request) {
        if (request.type() != null && converter.findExchangeRateType(request.type()).isEmpty()) {
            throw new IllegalArgumentException("§11.8.2 no exchange rate type " + request.type() + " is kept");
        }
        ExchangeRate rate = new ExchangeRate(Requests.currency(currencies, request.from()),
                Requests.currency(currencies, request.to()), Requests.required(request.rate(), "rate"),
                new ValidityPeriod(request.validFrom(), request.validTo()), request.type());
        BigDecimal value = rate.rate().stripTrailingZeros();
        if (value.scale() > 9 || value.precision() - value.scale() > 10) {
            throw new IllegalArgumentException("a rate is kept to at most 10 digits before the point and 9 after");
        }
        try {
            converter.addExchangeRate(rate);
        } catch (IllegalArgumentException overlap) { // the type and rate are checked, so this is the overlap rule
            throw new ResponseStatusException(HttpStatus.CONFLICT, overlap.getMessage(), overlap);
        }
        return ResponseEntity.created(URI.create("/api/exchange-rates")).body(ExchangeRateView.of(rate));
    }

    /** {@code amount} of {@code from} in {@code to}, at the rate (of {@code type}, if given) valid {@code at}. */
    @GetMapping("/conversions")
    ConversionView convert(@RequestParam BigDecimal amount, @RequestParam String from, @RequestParam String to,
            @RequestParam(required = false) Instant at, @RequestParam(required = false) String type) {
        Currency source = Requests.currency(currencies, from);
        Currency target = Requests.currency(currencies, to);
        Instant when = Objects.requireNonNullElseGet(at, Instant::now);
        ExchangeRate rate = converter.exchangeRateAt(source, target, type, when)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no " + from + "→" + to
                        + (type == null ? "" : " " + type) + " rate at " + when));
        dev.archetypes.money.Money money = new dev.archetypes.money.Money(amount, source);
        return new ConversionView(MoneyView.of(money), MoneyView.of(converter.exchange(money, target, rate)),
                ExchangeRateView.of(rate));
    }
}

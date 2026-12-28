package dev.archetypes.example.spring.web;

import dev.archetypes.example.spring.inventory.OrderStock;
import dev.archetypes.product.SerialNumber;
import java.util.List;

/**
 * What became of one stock-tracked product on a sales order (Phase 16): {@code RESERVED} with its serial numbers,
 * {@code WAITING} at a position on the waiting list, {@code FULFILLED} or {@code CANCELLED}.
 */
public record OrderStockView(String product, String state, List<String> serials, Integer waitingPosition) {

    static OrderStockView of(OrderStock.ProductStock stock) {
        return new OrderStockView(stock.product().identifier(), stock.state().name(),
                stock.serials().stream().map(SerialNumber::identifier).toList(), stock.waitingPosition());
    }
}

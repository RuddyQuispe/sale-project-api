package edu.bo.uyunidev.sale.project.modulith.inventory.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** Rendered by Spring as an RFC 9457 problem; {@code code} is the stable value the client relies on. */
public class InsufficientStockException extends ErrorResponseException {

    public InsufficientStockException(Long productId) {
        super(HttpStatus.CONFLICT);
        this.getBody().setDetail("Insufficient stock for product " + productId);
        this.getBody().setProperty("code", "INVENTORY_INSUFFICIENT_STOCK");
    }
}

package edu.bo.uyunidev.sale.project.modulith.inventory.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** Rendered by Spring as an RFC 9457 problem; {@code code} is the stable value the client relies on. */
public class ProductNotFoundException extends ErrorResponseException {

    public ProductNotFoundException() {
        super(HttpStatus.NOT_FOUND);
        this.getBody().setDetail("Product not found");
        this.getBody().setProperty("code", "INVENTORY_PRODUCT_NOT_FOUND");
    }
}

package edu.bo.uyunidev.sale.project.modulith.inventory.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** Rendered by Spring as an RFC 9457 problem; {@code code} is the stable value the client relies on. */
public class DuplicateSkuException extends ErrorResponseException {

    public DuplicateSkuException() {
        super(HttpStatus.CONFLICT);
        this.getBody().setDetail("A product with this SKU already exists");
        this.getBody().setProperty("code", "INVENTORY_DUPLICATE_SKU");
    }
}

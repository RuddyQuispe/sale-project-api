package edu.bo.uyunidev.sale.project.modulith.order.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** Rendered by Spring as an RFC 9457 problem; {@code code} is the stable value the client relies on. */
public class OrderNotFoundException extends ErrorResponseException {

    public OrderNotFoundException() {
        super(HttpStatus.NOT_FOUND);
        this.getBody().setDetail("Order not found");
        this.getBody().setProperty("code", "ORDER_NOT_FOUND");
    }
}

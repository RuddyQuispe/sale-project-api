package edu.bo.uyunidev.sale.project.modulith.security;

import java.time.Instant;

/** Attempts counted for one client and endpoint until {@code end}. */
record RateLimitWindow(Instant end, Integer attempts) {
}

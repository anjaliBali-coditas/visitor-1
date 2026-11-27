package com.coditas.visitor.mail;

/**
 * A fully rendered email.
 *
 * @param qrText if not null, a QR code for this text is attached inline and can be referenced as {@code cid:qr}
 */
public record EmailMessage(String to, String subject, String html, String qrText) {}

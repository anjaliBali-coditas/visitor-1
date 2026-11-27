package com.coditas.visitor.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.coditas.visitor.config.AppProperties;
import com.coditas.visitor.qr.QrCodeService;

import jakarta.mail.internet.MimeMessage;

/** Sends emails on a background thread. When mail is disabled, the email is logged instead. */
@Component
public class EmailDispatcher {

    private static final Logger log = LoggerFactory.getLogger(EmailDispatcher.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final AppProperties props;
    private final QrCodeService qr;

    public EmailDispatcher(ObjectProvider<JavaMailSender> mailSender, AppProperties props, QrCodeService qr) {
        this.mailSender = mailSender;
        this.props = props;
        this.qr = qr;
    }

    @Async
    public void send(EmailMessage msg) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (!props.mail().enabled() || sender == null) {
            log.info("[MAIL disabled] To: {} | Subject: {}", msg.to(), msg.subject());
            log.debug("[MAIL disabled] Body:\n{}", msg.html());
            return;
        }
        try {
            MimeMessage mime = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
            helper.setFrom(props.mail().from());
            helper.setTo(msg.to());
            helper.setSubject(msg.subject());
            helper.setText(msg.html(), true);
            if (msg.qrText() != null) {
                helper.addInline("qr", new ByteArrayResource(qr.png(msg.qrText(), 240)), "image/png");
            }
            sender.send(mime);
            log.info("Email sent to {} | {}", msg.to(), msg.subject());
        } catch (Exception e) {
            log.error("Failed to send email to {} | {}: {}", msg.to(), msg.subject(), e.getMessage());
        }
    }
}

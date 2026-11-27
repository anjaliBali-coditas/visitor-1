package com.coditas.visitor.mail;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.coditas.visitor.config.AppProperties;

/** Queues emails so they are only sent once the surrounding database transaction has committed. */
@Service
public class EmailService {

    private final EmailDispatcher dispatcher;
    private final AppProperties props;

    public EmailService(EmailDispatcher dispatcher, AppProperties props) {
        this.dispatcher = dispatcher;
        this.props = props;
    }

    public boolean isEnabled() {
        return props.mail().enabled();
    }

    public void queue(EmailMessage msg) {
        if (msg.to() == null || msg.to().isBlank()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatcher.send(msg);
                }
            });
        } else {
            dispatcher.send(msg);
        }
    }
}

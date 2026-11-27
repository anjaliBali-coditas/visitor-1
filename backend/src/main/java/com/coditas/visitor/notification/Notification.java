package com.coditas.visitor.notification;

import java.time.Instant;

import com.coditas.visitor.interview.Interview;
import com.coditas.visitor.user.AppUser;
import com.coditas.visitor.visit.Visit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** In-app alert shown in the user's notification bell. */
@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id")
    private AppUser recipient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interview_id")
    private Interview interview;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visit_id")
    private Visit visit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NotificationType type;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(nullable = false)
    private boolean emailSent;

    private Instant readAt;

    @Column(nullable = false)
    private Instant createdAt;

    protected Notification() {}

    public Notification(AppUser recipient, Interview interview, Visit visit, NotificationType type, String title,
                        String message, boolean emailSent) {
        this.recipient = recipient;
        this.interview = interview;
        this.visit = visit;
        this.type = type;
        this.title = title;
        this.message = message;
        this.emailSent = emailSent;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public AppUser getRecipient() { return recipient; }
    public Interview getInterview() { return interview; }
    public Visit getVisit() { return visit; }
    public NotificationType getType() { return type; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public boolean isEmailSent() { return emailSent; }
    public Instant getReadAt() { return readAt; }
    public void setReadAt(Instant readAt) { this.readAt = readAt; }
    public Instant getCreatedAt() { return createdAt; }
}

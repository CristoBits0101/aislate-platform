package com.aislate.learning.adapter.out.persistence;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

/**
 * JPA representation of the {@code cards} table.
 *
 * <p>{@code user_id} is denormalized from the deck so the composite index
 * {@code (user_id, due_at)} can serve due-card queries directly — that
 * index is the persistent priority queue behind the study endpoint.</p>
 */
@Entity
@Table(name = "cards")
public class CardJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "deck_id", nullable = false)
    private DeckJpaEntity deck;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "front", nullable = false, length = 2000)
    private String front;

    @Column(name = "back", nullable = false, length = 2000)
    private String back;

    @Column(name = "easiness_factor", nullable = false)
    private double easinessFactor;

    @Column(name = "repetitions", nullable = false)
    private int repetitions;

    @Column(name = "interval_days", nullable = false)
    private int intervalDays;

    @Column(name = "due_at", nullable = false)
    private Instant dueAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CardJpaEntity() {
        // required by JPA
    }

    public CardJpaEntity(
            UUID id, UUID userId, String front, String back,
            double easinessFactor, int repetitions, int intervalDays, Instant dueAt) {
        this.id = id;
        this.userId = userId;
        this.front = front;
        this.back = back;
        this.easinessFactor = easinessFactor;
        this.repetitions = repetitions;
        this.intervalDays = intervalDays;
        this.dueAt = dueAt;
    }

    @PrePersist
    void onPersist() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public DeckJpaEntity getDeck() {
        return deck;
    }

    void setDeck(DeckJpaEntity deck) {
        this.deck = deck;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getFront() {
        return front;
    }

    public String getBack() {
        return back;
    }

    public double getEasinessFactor() {
        return easinessFactor;
    }

    public int getRepetitions() {
        return repetitions;
    }

    public int getIntervalDays() {
        return intervalDays;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public void updateSchedule(double easinessFactor, int repetitions, int intervalDays, Instant dueAt) {
        this.easinessFactor = easinessFactor;
        this.repetitions = repetitions;
        this.intervalDays = intervalDays;
        this.dueAt = dueAt;
    }
}

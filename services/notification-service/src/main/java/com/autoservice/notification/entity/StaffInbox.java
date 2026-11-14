package com.autoservice.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "staff_inboxes")
@Getter
@Setter
@NoArgsConstructor
public class StaffInbox {

    @Id
    @Column(length = 50)
    private String username;

    @Column(name = "last_read_at", nullable = false)
    private Instant lastReadAt;

    public StaffInbox(String username, Instant lastReadAt) {
        this.username = username;
        this.lastReadAt = lastReadAt;
    }
}

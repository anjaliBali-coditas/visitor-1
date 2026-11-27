package com.coditas.visitor.jobrole;

import com.coditas.visitor.common.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** A job position and the interview time allotted to each candidate for it. */
@Entity
@Table(name = "job_roles")
public class JobRole extends BaseEntity {

    @Column(nullable = false, unique = true, length = 120)
    private String title;

    @Column(length = 120)
    private String department;

    /** Allotted interview duration per candidate, in minutes. */
    @Column(nullable = false)
    private Integer slotMinutes;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false)
    private boolean active = true;

    protected JobRole() {}

    public JobRole(String title, String department, int slotMinutes, String description) {
        this.title = title;
        this.department = department;
        this.slotMinutes = slotMinutes;
        this.description = description;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public int getSlotMinutes() { return slotMinutes; }
    public void setSlotMinutes(int slotMinutes) { this.slotMinutes = slotMinutes; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}

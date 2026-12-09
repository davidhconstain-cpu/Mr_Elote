package com.vivanetpay.persistence;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Repositorio de {@code license_state}. */
public final class LicenseRepository {

    /** Fila de licencia. */
    public record Row(String licenseId, String status, Instant trialStartedAt, Instant trialEndsAt,
                      Instant lastCheckAt, Instant maxSeenAt, Instant updatedAt) {
    }

    public Optional<Row> find(Connection c, String licenseId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT * FROM license_state WHERE license_id = ?")) {
            ps.setString(1, licenseId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new Row(rs.getString("license_id"), rs.getString("status"),
                        Jdbc.getInstant(rs, "trial_started_at"), Jdbc.getInstant(rs, "trial_ends_at"),
                        Jdbc.getInstant(rs, "last_check_at"), Jdbc.getInstant(rs, "max_seen_at"),
                        Jdbc.getInstant(rs, "updated_at")));
            }
        }
    }

    public void upsert(Connection c, Row r) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO license_state (license_id, status, trial_started_at, "
                + "trial_ends_at, last_check_at, max_seen_at, updated_at) VALUES (?,?,?,?,?,?,?) "
                + "ON CONFLICT(license_id) DO UPDATE SET status = excluded.status, trial_ends_at = excluded.trial_ends_at, "
                + "last_check_at = excluded.last_check_at, "
                + "max_seen_at = excluded.max_seen_at, updated_at = excluded.updated_at")) {
            ps.setString(1, r.licenseId());
            ps.setString(2, r.status());
            Jdbc.setInstant(ps, 3, r.trialStartedAt());
            Jdbc.setInstant(ps, 4, r.trialEndsAt());
            Jdbc.setInstant(ps, 5, r.lastCheckAt());
            Jdbc.setInstant(ps, 6, r.maxSeenAt());
            Jdbc.setInstant(ps, 7, r.updatedAt());
            ps.executeUpdate();
        }
    }

    /** Activación registrada con un código firmado. */
    public record Activation(String licenseId, String customer, String plan, String equipment, Instant expiresAt,
                             Instant activatedAt, String code) {
    }

    /** Código de equipo de esta instalación, si ya se generó. */
    public Optional<String> installId(Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT install_id FROM install_identity WHERE id = 1");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? Optional.of(rs.getString(1)) : Optional.empty();
        }
    }

    public void saveInstallId(Connection c, String installId, Instant now) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT OR IGNORE INTO install_identity (id, install_id, created_at) VALUES (1, ?, ?)")) {
            ps.setString(1, installId);
            Jdbc.setInstant(ps, 2, now);
            ps.executeUpdate();
        }
    }

    /** Inserta o reemplaza la activación con el mismo id de licencia. */
    public void saveActivation(Connection c, Activation a) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO license_activation (license_id, customer, plan, "
                + "equipment, expires_at, activated_at, code) VALUES (?,?,?,?,?,?,?) ON CONFLICT(license_id) DO UPDATE "
                + "SET customer = excluded.customer, plan = excluded.plan, equipment = excluded.equipment, "
                + "expires_at = excluded.expires_at, code = excluded.code")) {
            ps.setString(1, a.licenseId());
            ps.setString(2, a.customer());
            ps.setString(3, a.plan());
            ps.setString(4, a.equipment());
            Jdbc.setInstant(ps, 5, a.expiresAt());
            Jdbc.setInstant(ps, 6, a.activatedAt());
            ps.setString(7, a.code());
            ps.executeUpdate();
        }
    }

    /** Activaciones, la de vencimiento más lejano primero. */
    public List<Activation> activations(Connection c) throws SQLException {
        List<Activation> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT * FROM license_activation ORDER BY expires_at DESC, activated_at DESC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(new Activation(rs.getString("license_id"), rs.getString("customer"), rs.getString("plan"),
                        rs.getString("equipment"), Jdbc.getInstant(rs, "expires_at"),
                        Jdbc.getInstant(rs, "activated_at"), rs.getString("code")));
            }
        }
        return out;
    }
}

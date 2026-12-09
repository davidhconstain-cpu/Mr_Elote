package com.vivanetpay.persistence;

import com.vivanetpay.cash.CashShift;
import com.vivanetpay.reporting.PeriodTotals;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Repositorio de {@code cash_shift}. */
public final class CashShiftRepository {

    public Optional<CashShift> findOpen(Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT * FROM cash_shift WHERE closed_at IS NULL ORDER BY opened_at DESC LIMIT 1");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? Optional.of(map(rs)) : Optional.empty();
        }
    }

    public Optional<CashShift> find(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT * FROM cash_shift WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public long insertOpen(Connection c, String cashier, Instant openedAt, String actor) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO cash_shift (cashier, opened_at, opened_by) VALUES (?,?,?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, cashier);
            Jdbc.setInstant(ps, 2, openedAt);
            ps.setString(3, actor);
            ps.executeUpdate();
            return Jdbc.generatedId(ps);
        }
    }

    public void close(Connection c, long id, Instant closedAt, String actor, Long declared, PeriodTotals t, String note)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE cash_shift SET closed_at = ?, closed_by = ?, "
                + "declared_total = ?, confirmed_total = ?, confirmed_count = ?, unconfirmed_total = ?, "
                + "unconfirmed_count = ?, note = ? WHERE id = ? AND closed_at IS NULL")) {
            Jdbc.setInstant(ps, 1, closedAt);
            ps.setString(2, actor);
            Jdbc.setLong(ps, 3, declared);
            ps.setLong(4, t.confirmedTotal());
            ps.setInt(5, t.confirmedCount());
            ps.setLong(6, t.unconfirmedTotal());
            ps.setInt(7, t.unconfirmedCount());
            ps.setString(8, note);
            ps.setLong(9, id);
            if (ps.executeUpdate() != 1) {
                throw new PersistenceException("El turno " + id + " no existe o ya estaba cerrado");
            }
        }
    }

    /** Turnos cerrados en [from, to), en orden de cierre. */
    public List<CashShift> closedBetween(Connection c, Instant from, Instant to) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT * FROM cash_shift WHERE closed_at >= ? AND closed_at < ? "
                + "ORDER BY closed_at")) {
            Jdbc.setInstant(ps, 1, from);
            Jdbc.setInstant(ps, 2, to);
            return list(ps);
        }
    }

    /** Últimos turnos cerrados, el más reciente primero. */
    public List<CashShift> recentClosed(Connection c, int limit) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT * FROM cash_shift WHERE closed_at IS NOT NULL ORDER BY closed_at DESC LIMIT ?")) {
            ps.setInt(1, limit);
            return list(ps);
        }
    }

    private static List<CashShift> list(PreparedStatement ps) throws SQLException {
        List<CashShift> out = new ArrayList<>();
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(map(rs));
            }
        }
        return out;
    }

    private static CashShift map(ResultSet rs) throws SQLException {
        Long cc = Jdbc.getLong(rs, "confirmed_count");
        Long uc = Jdbc.getLong(rs, "unconfirmed_count");
        return new CashShift(rs.getLong("id"), rs.getString("cashier"), Jdbc.getInstant(rs, "opened_at"),
                Jdbc.getInstant(rs, "closed_at"), Jdbc.getLong(rs, "declared_total"),
                Jdbc.getLong(rs, "confirmed_total"), cc == null ? null : cc.intValue(),
                Jdbc.getLong(rs, "unconfirmed_total"), uc == null ? null : uc.intValue(), rs.getString("note"));
    }
}

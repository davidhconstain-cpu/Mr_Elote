package com.vivanetpay.summary;

import com.vivanetpay.cash.CashShiftService;
import com.vivanetpay.domain.AppTime;
import com.vivanetpay.persistence.ReportingQueries;

import java.time.Clock;
import java.time.LocalDate;

/** Arma el resumen de un día. Accede a la base: llamar fuera del hilo de UI. */
public final class DailySummaryService {
    private final ReportingQueries queries;
    private final CashShiftService shifts;
    private final Clock clock;

    public DailySummaryService(ReportingQueries queries, CashShiftService shifts, Clock clock) {
        this.queries = queries;
        this.shifts = shifts;
        this.clock = clock;
    }

    public DailySummary today() {
        return build(AppTime.localDate(clock.instant()));
    }

    public DailySummary build(LocalDate day) {
        LocalDate prev = day.minusDays(1);
        return new DailySummary(day,
                queries.totals(AppTime.startOfDay(day), AppTime.endOfDay(day)),
                queries.totals(AppTime.startOfDay(prev), AppTime.endOfDay(prev)),
                queries.largestConfirmed(AppTime.startOfDay(day), AppTime.endOfDay(day)),
                queries.pendingReviewCount(),
                shifts.closedOn(day));
    }
}

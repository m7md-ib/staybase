# 0002: One row per booked night
**Status:** accepted, 2026-12-22

**Context:** Two people can book the same room at once. MySQL has no overlap constraint for dates.
**Decision:** Store each night in `reservation_night`, unique per room and night while active.
**Alternatives:** Lock the room and check for overlaps (safe only if every code path remembers);
check in Java only (unsafe under concurrency).
**Consequences:** The database guarantees the rule, and each night keeps its seasonal price. Costs
more rows, a small amount for one hotel.

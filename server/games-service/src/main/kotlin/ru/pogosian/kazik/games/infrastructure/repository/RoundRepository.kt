package ru.pogosian.kazik.games.infrastructure.repository

import org.springframework.dao.DuplicateKeyException
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.jdbc.core.RowMapper
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import ru.pogosian.kazik.common.business.IdempotencyKey
import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.common.business.PageQuery
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.infrastructure.repository.instant
import ru.pogosian.kazik.common.infrastructure.repository.toSql
import ru.pogosian.kazik.games.business.exceptions.DuplicateRoundException
import ru.pogosian.kazik.games.business.rounds.Round
import ru.pogosian.kazik.games.business.rounds.RoundStatus
import ru.pogosian.kazik.games.business.slots.Symbol
import java.time.Instant
import java.util.UUID

private const val ROUND_COLUMNS =
    "id, user_id, idempotency_key, machine_code, paytable_version, bet_minor, reels, win_minor, jackpot_minor, status, created_at, updated_at"

private val roundMapper = RowMapper { rs, _ ->
    Round(
        id = rs.getObject("id", UUID::class.java),
        userId = UserId(rs.getObject("user_id", UUID::class.java)),
        idempotencyKey = IdempotencyKey(rs.getString("idempotency_key")),
        machineCode = rs.getString("machine_code"),
        paytableVersion = rs.getInt("paytable_version"),
        bet = NaeBalls(rs.getLong("bet_minor")),
        reels = rs.getString("reels").split(",").map(Symbol::valueOf),
        win = NaeBalls(rs.getLong("win_minor")),
        jackpotWin = NaeBalls(rs.getLong("jackpot_minor")),
        status = RoundStatus.valueOf(rs.getString("status")),
        createdAt = rs.instant("created_at"),
        updatedAt = rs.instant("updated_at"),
    )
}

@Repository
class RoundRepository(private val jdbcClient: JdbcClient) {
    fun insert(round: Round): Round {
        try {
            jdbcClient.sql(
                """
                INSERT INTO rounds (id, user_id, idempotency_key, machine_code, paytable_version, bet_minor, reels, win_minor, jackpot_minor,
                                    status, created_at, updated_at)
                VALUES (:id, :userId, :key, :machineCode, :paytableVersion, :bet, :reels, :win, :jackpot, :status, :createdAt, :updatedAt)
                """,
            )
                .param("id", round.id)
                .param("userId", round.userId.value)
                .param("key", round.idempotencyKey.value)
                .param("machineCode", round.machineCode)
                .param("paytableVersion", round.paytableVersion)
                .param("bet", round.bet.minor)
                .param("reels", round.reels.joinToString(",") { it.name })
                .param("win", round.win.minor)
                .param("jackpot", round.jackpotWin.minor)
                .param("status", round.status.name)
                .param("createdAt", round.createdAt.toSql())
                .param("updatedAt", round.updatedAt.toSql())
                .update()
        } catch (exception: DuplicateKeyException) {
            throw DuplicateRoundException()
        }
        return round
    }

    fun update(round: Round) {
        val updated = jdbcClient.sql("UPDATE rounds SET win_minor = :win, jackpot_minor = :jackpot, status = :status, updated_at = :updatedAt WHERE id = :id")
            .param("id", round.id)
            .param("win", round.win.minor)
            .param("jackpot", round.jackpotWin.minor)
            .param("status", round.status.name)
            .param("updatedAt", round.updatedAt.toSql())
            .update()
        if (updated != 1) throw OptimisticLockingFailureException("round ${round.id} disappeared")
    }

    fun lockById(id: UUID): Round? = jdbcClient.sql("SELECT $ROUND_COLUMNS FROM rounds WHERE id = :id FOR UPDATE")
        .param("id", id)
        .query(roundMapper)
        .list()
        .firstOrNull()

    fun findById(id: UUID): Round? = jdbcClient.sql("SELECT $ROUND_COLUMNS FROM rounds WHERE id = :id")
        .param("id", id)
        .query(roundMapper)
        .list()
        .firstOrNull()

    fun findByUserAndKey(userId: UserId, key: IdempotencyKey): Round? =
        jdbcClient.sql("SELECT $ROUND_COLUMNS FROM rounds WHERE user_id = :userId AND idempotency_key = :key")
            .param("userId", userId.value)
            .param("key", key.value)
            .query(roundMapper)
            .list()
            .firstOrNull()

    fun findByUser(userId: UserId, page: PageQuery): List<Round> =
        jdbcClient.sql("SELECT $ROUND_COLUMNS FROM rounds WHERE user_id = :userId ORDER BY created_at DESC, id DESC LIMIT :limit OFFSET :offset")
            .param("userId", userId.value)
            .param("limit", page.size)
            .param("offset", page.offset)
            .query(roundMapper)
            .list()

    fun findRecentJackpots(limit: Int): List<Round> =
        jdbcClient.sql("SELECT $ROUND_COLUMNS FROM rounds WHERE jackpot_minor > 0 ORDER BY created_at DESC, id DESC LIMIT :limit")
            .param("limit", limit)
            .query(roundMapper)
            .list()

    fun findStuck(updatedBefore: Instant, limit: Int): List<Round> = jdbcClient.sql(
        """
            SELECT $ROUND_COLUMNS FROM rounds
            WHERE status IN ('PENDING', 'BET_PLACED') AND updated_at < :updatedBefore
            ORDER BY updated_at
            LIMIT :limit
            """,
    )
        .param("updatedBefore", updatedBefore.toSql())
        .param("limit", limit)
        .query(roundMapper)
        .list()
}

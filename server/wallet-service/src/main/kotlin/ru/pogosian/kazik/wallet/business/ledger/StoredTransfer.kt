package ru.pogosian.kazik.wallet.business.ledger

import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.wallet.api.TransferKind
import java.util.UUID

data class StoredTransfer(val id: UUID, val kind: TransferKind, val amounts: Map<UUID, NaeBalls>)

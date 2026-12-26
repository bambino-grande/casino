package ru.pogosian.kazik.client.business.exceptions

import ru.pogosian.kazik.client.business.tr

enum class FailureKind { NETWORK, TIMEOUT, SERVER, REJECTED, SESSION_EXPIRED }

private val IN_PROGRESS_CODES = setOf("ROUND_IN_PROGRESS", "DUPLICATE", "CONCURRENT_MODIFICATION")

private val MESSAGES
    get() = mapOf(
        "INVALID_CREDENTIALS" to tr("Неверное имя пользователя или пароль.", "Wrong username or password."),
        "USERNAME_TAKEN" to tr("Это имя уже занято. Выберите другое или войдите.", "This username is taken. Choose another or log in."),
        "EMAIL_TAKEN" to tr("Аккаунт с таким email уже есть.", "An account with this email already exists."),
        "WEAK_PASSWORD" to tr("Пароль слишком простой. Придумайте другой.", "This password is too simple. Choose another."),
        "IDENTITY_PROVIDER_UNAVAILABLE" to
            tr("Сервис входа временно недоступен. Попробуйте чуть позже.", "Sign-in is temporarily unavailable. Try again later."),
        "INSUFFICIENT_FUNDS" to tr(
            "Не хватает наеБАЛЛОВ. Пополните кошелёк или уменьшите ставку.",
            "Not enough naeBALLS. Top up your wallet or lower the bet.",
        ),
        "INVALID_BET" to tr("Такая ставка не принимается.", "This bet is not accepted."),
        "WALLET_UNAVAILABLE" to tr("Кошелёк временно недоступен.", "The wallet is temporarily unavailable."),
        "ROUND_IN_PROGRESS" to tr("Этот спин ещё выполняется.", "This spin is still in progress."),
        "CARD_INSUFFICIENT_FUNDS" to tr("На карте не хватает денег.", "Not enough money on the card."),
        "INVALID_CARD_DETAILS" to
            tr("Банк не принял данные карты. Проверьте номер, срок и CVV.", "The bank rejected the card details. Check the number, date and CVV."),
        "CARD_UNAVAILABLE" to tr("Карта недоступна. Используйте другую.", "This card is unavailable. Use another one."),
        "PAYMENT_DECLINED" to tr("Банк отклонил платёж.", "The bank declined the payment."),
        "PAYMENT_PROVIDER_UNAVAILABLE" to tr("Банк временно недоступен.", "The bank is temporarily unavailable."),
        "PAYMENT_PROVIDER_NOT_CONFIGURED" to
            tr("Оплата на сервере не настроена. Деньги не списаны.", "Payments are not set up on the server. You were not charged."),
        "IDEMPOTENCY_KEY_REUSED" to
            tr("Данные отличаются от первой попытки. Проверьте историю платежей.", "The data differs from the first attempt. Check your payment history."),
        "PRIZE_IMAGE_MISSING" to tr("Картинка пропала из хранилища сервера.", "The picture is missing on the server."),
    )

class ApiException(val kind: FailureKind, val code: String?, val status: Int?, cause: Throwable?) : Exception("$kind $status $code", cause) {
    constructor(kind: FailureKind, cause: Throwable?) : this(kind, null, null, cause)

    val outcomeUnknown: Boolean
        get() = when {
            code == "PAYMENT_PROVIDER_NOT_CONFIGURED" -> false
            code in IN_PROGRESS_CODES -> true
            else -> kind == FailureKind.NETWORK || kind == FailureKind.TIMEOUT || kind == FailureKind.SERVER
        }

    val userMessage: String
        get() = MESSAGES[code] ?: when (kind) {
            FailureKind.NETWORK -> tr("Нет связи с сервером. Проверьте интернет.", "No connection to the server. Check your internet.")
            FailureKind.TIMEOUT -> tr("Сервер не ответил вовремя.", "The server did not respond in time.")
            FailureKind.SERVER -> tr("Сервис временно недоступен. Попробуйте чуть позже.", "The service is temporarily unavailable. Try again later.")
            FailureKind.SESSION_EXPIRED -> tr("Сеанс закончился. Войдите снова.", "Your session has ended. Log in again.")
            FailureKind.REJECTED -> tr("Сервер отклонил запрос. Проверьте введённые данные.", "The server rejected the request. Check what you entered.")
        }
}

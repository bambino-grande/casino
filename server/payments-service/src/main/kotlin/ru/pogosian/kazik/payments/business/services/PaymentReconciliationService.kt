package ru.pogosian.kazik.payments.business.services

interface PaymentReconciliationService {
    fun reconcile(): Int
}

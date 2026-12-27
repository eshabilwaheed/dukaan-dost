package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.AccountTransactionType
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.TimeRange

class DukaanTypeConverters {
    @TypeConverter
    fun fromPaymentMethod(value: PaymentMethod): String = value.name

    @TypeConverter
    fun toPaymentMethod(value: String): PaymentMethod =
        PaymentMethod.entries.firstOrNull { it.name == value } ?: PaymentMethod.CASH

    @TypeConverter
    fun fromPaymentStatus(value: PaymentStatus): String = value.name

    @TypeConverter
    fun toPaymentStatus(value: String): PaymentStatus =
        PaymentStatus.entries.firstOrNull { it.name == value } ?: PaymentStatus.PAID

    @TypeConverter
    fun fromTimeRange(value: TimeRange): String = value.name

    @TypeConverter
    fun toTimeRange(value: String): TimeRange =
        TimeRange.entries.firstOrNull { it.name == value } ?: TimeRange.TODAY

    @TypeConverter
    fun fromAccountTransactionType(value: AccountTransactionType): String = value.name

    @TypeConverter
    fun toAccountTransactionType(value: String): AccountTransactionType =
        AccountTransactionType.entries.firstOrNull { it.name == value }
            ?: AccountTransactionType.ADJUSTMENT
}

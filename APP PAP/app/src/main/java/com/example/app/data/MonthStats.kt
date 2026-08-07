package com.example.app.data

data class MonthStats(
    val total: Int,
    val delivered: Int,
    val failed: Int,
    val pending: Int
) {

    val successRate: Int
        get() = if (total == 0) 0 else ((delivered.toFloat() / total) * 100).toInt()

    companion object {

        /**
         * Gera estatísticas do mês atual
         * (baseado apenas no status atual dos endereços)
         */
        fun fromAddresses(addresses: List<Address>): MonthStats {

            val delivered = addresses.count { it.status == DeliveryStatus.DELIVERED }
            val failed = addresses.count { it.status == DeliveryStatus.FAILED }
            val pending = addresses.count { it.status == DeliveryStatus.PENDING }
            val total = addresses.size

            return MonthStats(
                total = total,
                delivered = delivered,
                failed = failed,
                pending = pending
            )
        }
    }
}


package com.example.lab2.data.remote

data class TransportResponse(
    val elements: List<TransportElement>
)

data class TransportElement(
    val id: Long,
    val type: String,
    val lat: Double? = null,
    val lon: Double? = null,
    val tags: Map<String, String>? = null,
    val center: TransportCenter? = null
)

data class TransportCenter(
    val lat: Double,
    val lon: Double
)


package com.example.lab2.data.remote

import android.location.Location
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream

class TransportRepository(
    private val cacheDirectory: File
) {

    private val api = RetrofitClient.transportApi

    companion object {
        private const val CACHE_VALIDITY_MS = 24L * 60L * 60L * 1000L
        private const val SEARCH_RADIUS_METERS = 8_000f
    }

    private data class Feed(
        val agency: String,
        val category: String?,
        val displayType: String
    ) {
        val cacheKey: String
            get() = "${agency}_${category ?: "default"}"
    }

    private data class LiveVehicle(
        val vehicleId: String,
        val routeId: String,
        val tripId: String,
        val latitude: Double,
        val longitude: Double,
        val bearing: Float?,
        val speed: Float?,
        val timestamp: Long?
    )

    suspend fun getNearbyTransport(
        latitude: Double,
        longitude: Double
    ): List<TransportElement> = withContext(Dispatchers.IO) {

        require(latitude in -90.0..90.0 && longitude in -180.0..180.0) {
            "The GPS coordinates are invalid."
        }

        val isMelakaLocation = isMelaka(latitude, longitude)

        val busFeeds = if (isMelakaLocation) {
            listOf(
                Feed("mybas-melaka", null, "Bus")
            )
        } else {
            listOf(
                Feed("prasarana", "rapid-bus-mrtfeeder", "Bus"),
                Feed("prasarana", "rapid-bus-kl", "Bus")
            )
        }

        val feeds = busFeeds + if (isMelakaLocation) {
            emptyList()
        } else {
            listOf(
                Feed("prasarana", "rapid-rail-kl", "Rail")
            )
        }

        val allTransport = mutableListOf<TransportElement>()
        val errors = mutableListOf<String>()

        // 1. Download static GTFS stops.
        for (feed in feeds) {
            try {
                val csv = getStopsCsv(feed)
                allTransport.addAll(parseStops(csv, feed))
            } catch (exception: Exception) {
                errors.add(
                    "Static ${feed.cacheKey}: " +
                            (exception.localizedMessage ?: "Download failed")
                )
            }
        }

        // 2. Download and decode real-time bus positions.
        for (feed in busFeeds) {
            try {
                allTransport.addAll(getLiveVehicles(feed))
            } catch (exception: Exception) {
                errors.add(
                    "Realtime ${feed.cacheKey}: " +
                            (exception.localizedMessage ?: "Download failed")
                )
            }
        }

        // 3. Keep results within 8 km of the current GPS location.
        val nearby = allTransport
            .mapNotNull { element ->
                val elementLat = element.lat ?: return@mapNotNull null
                val elementLon = element.lon ?: return@mapNotNull null

                val distance = distanceInMeters(
                    latitude,
                    longitude,
                    elementLat,
                    elementLon
                )

                if (distance <= SEARCH_RADIUS_METERS) {
                    element.copy(
                        tags = element.tags.orEmpty() +
                                ("distance_m" to distance.toInt().toString())
                    )
                } else {
                    null
                }
            }
            .distinctBy { it.id }
            .sortedBy {
                it.tags?.get("distance_m")?.toIntOrNull() ?: Int.MAX_VALUE
            }

        if (nearby.isEmpty()) {
            val errorDetails = errors.joinToString(" | ")

            throw Exception(
                if (errorDetails.isNotBlank()) {
                    "Unable to retrieve nearby Malaysian transport data. $errorDetails"
                } else {
                    "No transport stops or live vehicles were found within 8 km."
                }
            )
        }

        nearby
    }

    private fun isMelaka(
        latitude: Double,
        longitude: Double
    ): Boolean {
        return latitude in 1.75..2.75 &&
                longitude in 102.0..103.0
    }

    // Download the official static GTFS ZIP and extract stops.txt.
    private suspend fun getStopsCsv(feed: Feed): String {
        if (!cacheDirectory.exists()) {
            cacheDirectory.mkdirs()
        }

        val cacheFile = File(
            cacheDirectory,
            "gtfs_${feed.cacheKey}_stops.txt"
        )

        val cacheIsFresh = cacheFile.exists() &&
                System.currentTimeMillis() - cacheFile.lastModified() < CACHE_VALIDITY_MS

        if (cacheIsFresh && cacheFile.length() > 0L) {
            return cacheFile.readText(Charsets.UTF_8)
        }

        return try {
            val response = api.downloadStaticFeed(
                agency = feed.agency,
                category = feed.category
            )

            if (!response.isSuccessful) {
                throw Exception("HTTP ${response.code()}")
            }

            val body = response.body()
                ?: throw Exception("Empty GTFS ZIP response.")

            val stopsCsv = body.byteStream().use { input ->
                ZipInputStream(input).use { zip ->
                    var entry = zip.nextEntry
                    var result: String? = null

                    while (entry != null) {
                        if (entry.name.substringAfterLast("/") == "stops.txt") {
                            result = zip.readBytes().toString(Charsets.UTF_8)
                            break
                        }

                        zip.closeEntry()
                        entry = zip.nextEntry
                    }

                    result
                }
            } ?: throw Exception("GTFS ZIP does not contain stops.txt.")

            cacheFile.writeText(stopsCsv, Charsets.UTF_8)
            stopsCsv
        } catch (exception: Exception) {
            if (cacheFile.exists() && cacheFile.length() > 0L) {
                cacheFile.readText(Charsets.UTF_8)
            } else {
                throw exception
            }
        }
    }

    // Download and decode the official GTFS Realtime Protocol Buffers feed.
    // This decoder avoids the external protobuf-java dependency.
    private suspend fun getLiveVehicles(
        feed: Feed
    ): List<TransportElement> {

        val response = api.downloadVehiclePositions(
            agency = feed.agency,
            category = feed.category
        )

        if (!response.isSuccessful) {
            throw Exception("HTTP ${response.code()}")
        }

        val body = response.body()
            ?: throw Exception("Empty GTFS Realtime response.")

        val bytes = body.bytes()
        val vehicles = decodeFeedMessage(bytes)

        return vehicles.map { vehicle ->
            val tags = mutableMapOf(
                "name" to "Live Bus ${vehicle.vehicleId}",
                "vehicle" to "bus",
                "live_vehicle" to "true",
                "vehicle_id" to vehicle.vehicleId,
                "route_id" to vehicle.routeId,
                "trip_id" to vehicle.tripId,
                "transport_mode" to "Bus",
                "source" to "Malaysia GTFS Realtime",
                "agency" to feed.agency
            )

            vehicle.bearing?.let {
                tags["bearing"] = it.toString()
            }

            vehicle.speed?.let {
                tags["speed"] = it.toString()
            }

            vehicle.timestamp?.let {
                tags["timestamp"] = it.toString()
            }

            TransportElement(
                id = "vehicle:${feed.cacheKey}:${vehicle.vehicleId}".hashCode().toLong(),
                type = "vehicle",
                lat = vehicle.latitude,
                lon = vehicle.longitude,
                tags = tags
            )
        }
    }

    /*
     * GTFS Realtime protobuf field numbers:
     *
     * FeedMessage:
     *   entity = field 2
     *
     * FeedEntity:
     *   id = field 1
     *   vehicle = field 4
     *
     * VehiclePosition:
     *   trip = field 1
     *   position = field 2
     *   timestamp = field 5
     *   vehicle = field 8
     *
     * Position:
     *   latitude = field 1
     *   longitude = field 2
     *   bearing = field 3
     *   speed = field 5
     */

    private fun decodeFeedMessage(
        bytes: ByteArray
    ): List<LiveVehicle> {

        val reader = ProtoReader(bytes)
        val vehicles = mutableListOf<LiveVehicle>()

        while (!reader.isAtEnd()) {
            val tag = reader.readTag()
            val fieldNumber = tag ushr 3
            val wireType = tag and 7

            if (fieldNumber == 2 && wireType == 2) {
                val entityBytes = reader.readLengthDelimited()
                decodeFeedEntity(entityBytes)?.let {
                    vehicles.add(it)
                }
            } else {
                reader.skipField(wireType)
            }
        }

        return vehicles
    }

    private fun decodeFeedEntity(
        bytes: ByteArray
    ): LiveVehicle? {

        val reader = ProtoReader(bytes)

        var entityId = ""
        var vehicleBytes: ByteArray? = null

        while (!reader.isAtEnd()) {
            val tag = reader.readTag()
            val fieldNumber = tag ushr 3
            val wireType = tag and 7

            when {
                fieldNumber == 1 && wireType == 2 -> {
                    entityId = reader.readLengthDelimited()
                        .toString(Charsets.UTF_8)
                }

                fieldNumber == 4 && wireType == 2 -> {
                    vehicleBytes = reader.readLengthDelimited()
                }

                else -> reader.skipField(wireType)
            }
        }

        return vehicleBytes?.let {
            decodeVehiclePosition(it, entityId)
        }
    }

    private fun decodeVehiclePosition(
        bytes: ByteArray,
        entityId: String
    ): LiveVehicle? {

        val reader = ProtoReader(bytes)

        var tripBytes: ByteArray? = null
        var positionBytes: ByteArray? = null
        var descriptorBytes: ByteArray? = null
        var timestamp: Long? = null

        while (!reader.isAtEnd()) {
            val tag = reader.readTag()
            val fieldNumber = tag ushr 3
            val wireType = tag and 7

            when {
                fieldNumber == 1 && wireType == 2 -> {
                    tripBytes = reader.readLengthDelimited()
                }

                fieldNumber == 2 && wireType == 2 -> {
                    positionBytes = reader.readLengthDelimited()
                }

                fieldNumber == 5 && wireType == 0 -> {
                    timestamp = reader.readVarint()
                }

                fieldNumber == 8 && wireType == 2 -> {
                    descriptorBytes = reader.readLengthDelimited()
                }

                else -> reader.skipField(wireType)
            }
        }

        val position = positionBytes?.let {
            decodePosition(it)
        } ?: return null

        val descriptor = descriptorBytes?.let {
            decodeVehicleDescriptor(it)
        }

        val trip = tripBytes?.let {
            decodeTripDescriptor(it)
        }

        return LiveVehicle(
            vehicleId = descriptor?.first?.takeIf { it.isNotBlank() }
                ?: entityId,
            routeId = trip?.first.orEmpty(),
            tripId = trip?.second.orEmpty(),
            latitude = position.first,
            longitude = position.second,
            bearing = position.third,
            speed = position.fourth,
            timestamp = timestamp
        )
    }

    private fun decodePosition(
        bytes: ByteArray
    ): Quadruple<Double, Double, Float?, Float?> {

        val reader = ProtoReader(bytes)

        var latitude: Double? = null
        var longitude: Double? = null
        var bearing: Float? = null
        var speed: Float? = null

        while (!reader.isAtEnd()) {
            val tag = reader.readTag()
            val fieldNumber = tag ushr 3
            val wireType = tag and 7

            when {
                fieldNumber == 1 && wireType == 5 -> {
                    latitude = reader.readFloat().toDouble()
                }

                fieldNumber == 2 && wireType == 5 -> {
                    longitude = reader.readFloat().toDouble()
                }

                fieldNumber == 3 && wireType == 5 -> {
                    bearing = reader.readFloat()
                }

                fieldNumber == 5 && wireType == 5 -> {
                    speed = reader.readFloat()
                }

                else -> reader.skipField(wireType)
            }
        }

        return Quadruple(
            latitude ?: throw Exception("Vehicle position has no latitude."),
            longitude ?: throw Exception("Vehicle position has no longitude."),
            bearing,
            speed
        )
    }

    private fun decodeVehicleDescriptor(
        bytes: ByteArray
    ): Pair<String, String>? {

        val reader = ProtoReader(bytes)
        var vehicleId: String? = null

        while (!reader.isAtEnd()) {
            val tag = reader.readTag()
            val fieldNumber = tag ushr 3
            val wireType = tag and 7

            if (fieldNumber == 1 && wireType == 2) {
                vehicleId = reader.readLengthDelimited()
                    .toString(Charsets.UTF_8)
            } else {
                reader.skipField(wireType)
            }
        }

        return vehicleId?.let { it to "" }
    }

    private fun decodeTripDescriptor(
        bytes: ByteArray
    ): Pair<String, String> {

        val reader = ProtoReader(bytes)

        var tripId = ""
        var routeId = ""

        while (!reader.isAtEnd()) {
            val tag = reader.readTag()
            val fieldNumber = tag ushr 3
            val wireType = tag and 7

            when {
                fieldNumber == 1 && wireType == 2 -> {
                    tripId = reader.readLengthDelimited()
                        .toString(Charsets.UTF_8)
                }

                fieldNumber == 5 && wireType == 2 -> {
                    routeId = reader.readLengthDelimited()
                        .toString(Charsets.UTF_8)
                }

                else -> reader.skipField(wireType)
            }
        }

        return routeId to tripId
    }

    // Small protobuf wire-format reader.
    private class ProtoReader(
        private val data: ByteArray
    ) {
        private var position = 0

        fun isAtEnd(): Boolean = position >= data.size

        fun readTag(): Int {
            val tag = readVarint().toInt()

            if (tag == 0) {
                throw Exception("Invalid protobuf tag.")
            }

            return tag
        }

        fun readVarint(): Long {
            var result = 0L
            var shift = 0

            while (shift < 64) {
                if (position >= data.size) {
                    throw Exception("Unexpected end of protobuf data.")
                }

                val value = data[position++].toInt() and 0xFF

                result = result or
                        ((value and 0x7F).toLong() shl shift)

                if ((value and 0x80) == 0) {
                    return result
                }

                shift += 7
            }

            throw Exception("Invalid protobuf varint.")
        }

        fun readLengthDelimited(): ByteArray {
            val length = readVarint().toInt()

            if (length < 0 || position + length > data.size) {
                throw Exception("Invalid protobuf message length.")
            }

            val result = data.copyOfRange(position, position + length)
            position += length

            return result
        }

        fun readFloat(): Float {
            if (position + 4 > data.size) {
                throw Exception("Unexpected end of protobuf float.")
            }

            val bits =
                (data[position].toInt() and 0xFF) or
                        ((data[position + 1].toInt() and 0xFF) shl 8) or
                        ((data[position + 2].toInt() and 0xFF) shl 16) or
                        ((data[position + 3].toInt() and 0xFF) shl 24)

            position += 4

            return Float.fromBits(bits)
        }

        fun skipField(wireType: Int) {
            when (wireType) {
                0 -> readVarint()

                1 -> advance(8)

                2 -> {
                    val length = readVarint().toInt()
                    if (length < 0) {
                        throw Exception("Invalid protobuf field length.")
                    }
                    advance(length)
                }

                5 -> advance(4)

                else -> throw Exception(
                    "Unsupported protobuf wire type: $wireType"
                )
            }
        }

        private fun advance(count: Int) {
            if (count < 0 || position + count > data.size) {
                throw Exception("Unexpected end of protobuf data.")
            }

            position += count
        }
    }

    private data class Quadruple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )

    // Convert static GTFS stops into the existing TransportElement model.
    private fun parseStops(
        csv: String,
        feed: Feed
    ): List<TransportElement> {

        val lines = csv.lineSequence()
            .filter { it.isNotBlank() }
            .iterator()

        if (!lines.hasNext()) return emptyList()

        val headers = parseCsvLine(lines.next())
            .map { it.trim().removePrefix("\uFEFF") }

        val columns = headers.withIndex()
            .associate { it.value to it.index }

        fun value(fields: List<String>, name: String): String {
            val index = columns[name] ?: return ""
            return fields.getOrNull(index)?.trim().orEmpty()
        }

        val results = mutableListOf<TransportElement>()

        while (lines.hasNext()) {
            val fields = parseCsvLine(lines.next())

            val stopId = value(fields, "stop_id")
            val stopName = value(fields, "stop_name")
            val lat = value(fields, "stop_lat").toDoubleOrNull()
            val lon = value(fields, "stop_lon").toDoubleOrNull()

            if (
                stopId.isBlank() ||
                stopName.isBlank() ||
                lat == null ||
                lon == null
            ) {
                continue
            }

            val tags = if (feed.displayType == "Bus") {
                mapOf(
                    "name" to stopName,
                    "highway" to "bus_stop",
                    "transport_mode" to "Bus",
                    "source" to "Malaysia GTFS Static",
                    "agency" to feed.agency
                )
            } else {
                val category = value(fields, "category")
                val routeId = value(fields, "route_id")
                val classification =
                    "$category $routeId $stopName".uppercase()

                val isMrt = classification.contains("MRT")

                buildMap {
                    put("name", stopName)
                    put("transport_mode", if (isMrt) "MRT" else "Train")
                    put("source", "Malaysia GTFS Static")
                    put("agency", feed.agency)
                    put("route_id", routeId)
                    put("category", category)

                    if (isMrt) {
                        put("subway", "yes")
                    } else {
                        put("railway", "station")
                    }
                }
            }

            results.add(
                TransportElement(
                    id = "${feed.cacheKey}:$stopId".hashCode().toLong(),
                    type = "node",
                    lat = lat,
                    lon = lon,
                    tags = tags
                )
            )
        }

        return results
    }

    // CSV parser that supports quoted commas.
    private fun parseCsvLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val current = StringBuilder()

        var insideQuotes = false
        var index = 0

        while (index < line.length) {
            val character = line[index]

            when {
                character == '"' &&
                        insideQuotes &&
                        index + 1 < line.length &&
                        line[index + 1] == '"' -> {
                    current.append('"')
                    index++
                }

                character == '"' -> {
                    insideQuotes = !insideQuotes
                }

                character == ',' && !insideQuotes -> {
                    fields.add(current.toString())
                    current.setLength(0)
                }

                else -> {
                    current.append(character)
                }
            }

            index++
        }

        fields.add(current.toString())
        return fields
    }

    private fun distanceInMeters(
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double
    ): Float {
        val results = FloatArray(1)

        Location.distanceBetween(
            startLat,
            startLon,
            endLat,
            endLon,
            results
        )

        return results[0]
    }
}

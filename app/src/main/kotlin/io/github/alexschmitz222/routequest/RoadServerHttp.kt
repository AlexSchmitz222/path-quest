// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.routequest

import io.github.alexschmitz222.routequest.core.RoadServer
import java.io.FileNotFoundException
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** Loads road data over HTTP. The errors carry no address: it would name the district. */
object RoadServerHttp : RoadServer {
    override fun open(url: String): InputStream {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("User-Agent", "RouteQuest")
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) throw FileNotFoundException("HTTP $code")
            if (code != HttpURLConnection.HTTP_OK) throw IOException("HTTP $code")
            return object : FilterInputStream(connection.inputStream) {
                override fun close() = try {
                    super.close()
                } finally {
                    connection.disconnect()
                }
            }
        } catch (e: IOException) {
            connection.disconnect()
            throw e
        }
    }
}

package com.moneyflow.data.repository

import android.util.JsonReader
import android.util.JsonToken
import android.util.JsonWriter
import org.json.JSONArray
import org.json.JSONObject

/**
 * Streaming bridges between org.json values and [JsonWriter]/[JsonReader], so a backup is written
 * and read without one giant string (tens of MB at 50,000 records). The JSON itself is the same
 * as `JSONObject.toString()` produced, apart from insignificant escaping (old app versions read it
 * unchanged, and old files read here unchanged).
 */
internal object BackupJson {

  fun write(w: JsonWriter, v: Any?) {
    when (v) {
      null, JSONObject.NULL -> w.nullValue()
      is JSONObject -> {
        w.beginObject()
        val keys = v.keys()
        while (keys.hasNext()) { val k = keys.next(); w.name(k); write(w, v.opt(k)) }
        w.endObject()
      }
      is JSONArray -> { w.beginArray(); for (i in 0 until v.length()) write(w, v.opt(i)); w.endArray() }
      is Boolean -> w.value(v)
      is Long, is Int, is Short, is Byte -> w.value((v as Number).toLong())
      is Number -> w.value(v.toDouble())
      else -> w.value(v.toString())
    }
  }

  /** Reads any JSON value as org.json would have parsed it (objects, arrays, Long/Double, Boolean, String, NULL). */
  fun read(r: JsonReader): Any = when (r.peek()) {
    JsonToken.BEGIN_OBJECT -> readObject(r)
    JsonToken.BEGIN_ARRAY -> JSONArray().also { a -> r.beginArray(); while (r.hasNext()) a.put(read(r)); r.endArray() }
    JsonToken.STRING -> r.nextString()
    JsonToken.NUMBER -> r.nextString().let { it.toLongOrNull() ?: it.toDouble() }
    JsonToken.BOOLEAN -> r.nextBoolean()
    JsonToken.NULL -> { r.nextNull(); JSONObject.NULL }
    else -> throw IllegalStateException("unexpected ${r.peek()}")
  }

  fun readObject(r: JsonReader): JSONObject {
    val o = JSONObject()
    r.beginObject()
    while (r.hasNext()) o.put(r.nextName(), read(r))
    r.endObject()
    return o
  }
}

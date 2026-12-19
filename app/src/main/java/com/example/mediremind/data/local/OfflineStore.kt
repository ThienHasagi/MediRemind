package com.example.mediremind.data.local

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Durable local documents and an outbox. A server acknowledgement never erases a newer edit. */
class OfflineStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "offline-documents.json"))
    private var root = if (file.baseFile.exists()) file.openRead().use {
        JSONObject(it.readBytes().toString(Charsets.UTF_8))
    } else JSONObject().put("documents", JSONObject()).put("outbox", JSONObject())
    val revision = MutableStateFlow(0L)
    val syncError = MutableStateFlow<String?>(null)

    @Synchronized fun snapshot(): JSONObject = JSONObject(root.toString())
    @Synchronized fun restore(value: JSONObject) {
        require(value.has("documents") && value.has("outbox")) { "Bản sao lưu thiếu dữ liệu offline." }
        root = JSONObject(value.toString())
        persist()
    }
    @Synchronized fun documents(collection: String, pairCode: String): List<JSONObject> {
        val docs = root.getJSONObject("documents").optJSONObject(collection) ?: return emptyList()
        return docs.keys().asSequence().map { docs.getJSONObject(it) }
            .filter { it.optString("pairCode") == pairCode.trim().uppercase() }
            .map { JSONObject(it.toString()) }.toList()
    }
    @Synchronized fun put(collection: String, id: String, data: JSONObject, pending: Boolean = true) {
        collection(collection).put(id, data)
        if (pending) root.getJSONObject("outbox").put("$collection/$id", JSONObject()
            .put("token", UUID.randomUUID().toString()).put("data", data))
        persist()
    }
    @Synchronized fun delete(collection: String, id: String) {
        val old = collection(collection).optJSONObject(id)
        collection(collection).remove(id)
        root.getJSONObject("outbox").put("$collection/$id", JSONObject()
            .put("token", UUID.randomUUID().toString()).put("deleted", true)
            .put("pairCode", old?.optString("pairCode").orEmpty()))
        persist()
    }
    @Synchronized fun merge(collection: String, pairCode: String, values: Map<String, JSONObject>, authoritative: Boolean) {
        val docs = collection(collection)
        val pending = root.getJSONObject("outbox")
        if (authoritative) {
            docs.keys().asSequence().toList().filter { id ->
                docs.getJSONObject(id).optString("pairCode") == pairCode && id !in values && !pending.has("$collection/$id")
            }.forEach(docs::remove)
        }
        values.forEach { (id, value) -> if (!pending.has("$collection/$id")) docs.put(id, value) }
        persist()
    }
    @Synchronized fun pending(): Map<String, JSONObject> {
        val queue = root.getJSONObject("outbox")
        return queue.keys().asSequence().associateWith { JSONObject(queue.getJSONObject(it).toString()) }
    }
    @Synchronized fun acknowledge(path: String, token: String) {
        val queue = root.getJSONObject("outbox")
        if (queue.optJSONObject(path)?.optString("token") == token) { queue.remove(path); persist() }
    }
    private fun collection(name: String): JSONObject {
        val docs = root.getJSONObject("documents")
        return docs.optJSONObject(name) ?: JSONObject().also { docs.put(name, it) }
    }
    private fun persist() {
        val stream = file.startWrite()
        try { stream.write(root.toString().toByteArray(Charsets.UTF_8)); file.finishWrite(stream) }
        catch (failure: Exception) { file.failWrite(stream); throw failure }
        revision.value++
    }

    companion object {
        @Volatile private var instance: OfflineStore? = null
        fun get(context: Context): OfflineStore = instance ?: synchronized(this) {
            instance ?: OfflineStore(context.applicationContext).also { instance = it }
        }
    }
}

fun JSONObject.asMap(): Map<String, Any?> = keys().asSequence().associateWith { key -> jsonValue(get(key)) }
private fun jsonValue(value: Any?): Any? = when (value) {
    JSONObject.NULL, null -> null
    is JSONObject -> value.asMap()
    is JSONArray -> (0 until value.length()).map { jsonValue(value.get(it)) }
    else -> value
}

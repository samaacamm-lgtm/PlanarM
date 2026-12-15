package com.example.planarm

import com.example.planarm.data.cloud.ChangeType
import com.example.planarm.data.cloud.RemoteChange
import com.example.planarm.data.cloud.SyncEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Skenario dua perangkat yang berbagi satu "cloud" palsu. */
class SyncEngineTest {

    private data class Item(val key: String, val name: String, val updatedAt: Long)

    private fun fingerprint(item: Item) = "${item.name}|${item.updatedAt}"

    private class Cloud {
        val docs = LinkedHashMap<String, Map<String, Any?>>()
        val devices = mutableListOf<Device>()

        fun write(key: String, data: Map<String, Any?>) {
            docs[key] = data
            broadcast(RemoteChange(key, ChangeType.ADDED, data))
        }

        fun delete(key: String) {
            docs.remove(key)
            broadcast(RemoteChange(key, ChangeType.REMOVED, null))
        }

        private fun broadcast(change: RemoteChange) {
            devices.toList().forEach { it.receive(listOf(change)) }
        }
    }

    private inner class Device(val cloud: Cloud, withRemovals: Boolean = true) {
        val local = LinkedHashMap<String, Item>()
        var remoteWrites = 0

        val engine = SyncEngine<Item>(
            keyOf = { it.key },
            fingerprint = ::fingerprint,
            toData = { mapOf("name" to it.name, "updatedAt" to it.updatedAt) },
            fromData = { key, data -> Item(key, data["name"] as String, data["updatedAt"] as Long) },
            remoteWins = { remote, mine ->
                remote.updatedAt > mine.updatedAt ||
                    (remote.updatedAt == mine.updatedAt && fingerprint(remote) > fingerprint(mine))
            },
            applyRemote = { local[it.key] = it },
            removeLocal = if (withRemovals) ({ key -> local.remove(key) }) else null,
            writeRemote = { key, data -> remoteWrites++; cloud.write(key, data) },
            deleteRemote = { key -> cloud.delete(key) }
        )

        init {
            cloud.devices += this
        }

        fun receive(changes: List<RemoteChange>) = runBlocking {
            engine.onRemoteChanges(changes, local.values.toList())
            engine.pushLocal(local.values.toList())
        }

        fun connect() = receive(cloud.docs.map { RemoteChange(it.key, ChangeType.ADDED, it.value) })

        fun edit(item: Item) {
            local[item.key] = item
            engine.pushLocal(local.values.toList())
        }

        fun remove(key: String) {
            local.remove(key)
            engine.pushLocal(local.values.toList())
        }
    }

    @Test
    fun localOnlyDataIsUploaded() {
        val cloud = Cloud()
        val a = Device(cloud)
        a.local["p1"] = Item("p1", "Santai", 10)
        a.connect()

        assertTrue(cloud.docs.containsKey("p1"))
    }

    @Test
    fun newDeviceCopiesCloudDataWithoutEchoingIt() {
        val cloud = Cloud()
        val a = Device(cloud)
        a.local["p1"] = Item("p1", "Santai", 10)
        a.connect()
        val b = Device(cloud)
        b.connect()

        assertEquals("Santai", b.local["p1"]?.name)
        assertEquals(0, b.remoteWrites)
    }

    @Test
    fun editPropagatesWithoutPingPong() {
        val cloud = Cloud()
        val a = Device(cloud)
        val b = Device(cloud)
        a.local["p1"] = Item("p1", "Santai", 10)
        a.connect(); b.connect()
        a.edit(Item("p1", "Santai v2", 20))

        assertEquals("Santai v2", b.local["p1"]?.name)
        assertTrue(a.remoteWrites + b.remoteWrites <= 2)
    }

    @Test
    fun conflictingEditsConvergeToTheNewest() {
        val cloud = Cloud()
        val a = Device(cloud)
        val b = Device(cloud)
        a.local["p1"] = Item("p1", "Awal", 10)
        a.connect(); b.connect()
        a.local["p1"] = Item("p1", "Edit A", 30)
        b.local["p1"] = Item("p1", "Edit B", 20)
        a.engine.pushLocal(a.local.values.toList())
        b.engine.pushLocal(b.local.values.toList())

        assertEquals(a.local["p1"], b.local["p1"])
        assertEquals("Edit A", a.local["p1"]?.name)
        assertEquals("Edit A", cloud.docs["p1"]?.get("name"))
    }

    @Test
    fun tiedEditsStillConvergeWithoutLooping() {
        val cloud = Cloud()
        val a = Device(cloud)
        val b = Device(cloud)
        a.local["p1"] = Item("p1", "Awal", 10)
        a.connect(); b.connect()
        a.local["p1"] = Item("p1", "AAA", 50)
        b.local["p1"] = Item("p1", "BBB", 50)
        a.engine.pushLocal(a.local.values.toList())
        b.engine.pushLocal(b.local.values.toList())

        assertEquals(a.local["p1"], b.local["p1"])
        assertTrue(a.remoteWrites + b.remoteWrites < 10)
    }

    @Test
    fun deletionsPropagate() {
        val cloud = Cloud()
        val a = Device(cloud)
        val b = Device(cloud)
        a.local["p1"] = Item("p1", "X", 1)
        a.connect(); b.connect()
        a.remove("p1")

        assertFalse(cloud.docs.containsKey("p1"))
        assertFalse(b.local.containsKey("p1"))
    }

    @Test
    fun windowedCollectionsIgnoreCloudRemovals() {
        val cloud = Cloud()
        val a = Device(cloud, withRemovals = false)
        a.local["h1"] = Item("h1", "Lagu", 5)
        a.connect()
        cloud.docs.remove("h1")
        a.receive(listOf(RemoteChange("h1", ChangeType.REMOVED, null)))

        assertTrue(a.local.containsKey("h1"))
    }

    @Test
    fun devicesWithDifferentLocalDataEndUpWithTheUnion() {
        val cloud = Cloud()
        val a = Device(cloud)
        val b = Device(cloud)
        a.local["x"] = Item("x", "dari A", 1)
        b.local["y"] = Item("y", "dari B", 2)
        a.connect(); b.connect()
        a.connect()

        assertEquals(setOf("x", "y"), a.local.keys)
        assertEquals(setOf("x", "y"), b.local.keys)
    }
}

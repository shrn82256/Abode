// Verify discovery filtering, candidate identity and inventory comparisons without starting Tuya.
package abode

import com.thingclips.smart.android.ble.api.ScanDeviceBean
import org.junit.Assert.*
import org.junit.Test

class DiscoveryTest {
    @Test
    fun onlyUnboundWifiComboAdvertisementsQualify() {
        assertTrue(isWifiCombo(false, 301, "config_type_wifi"))
        assertTrue(isWifiCombo(false, 404, null))
        assertFalse(isWifiCombo(true, 301, "config_type_wifi"))
        assertFalse(isWifiCombo(false, 301, "config_type_single"))
        assertFalse(isWifiCombo(false, 0, null))
    }

    @Test
    fun repeatsDoNotCreateAnotherCardOrChangeTheChosenDevice() {
        val targets = ComboTargets()
        fun beacon(id: String) =
            ScanDeviceBean().also {
                it.uuid = id
                it.deviceType = 301
            }
        val original = beacon("first")
        assertTrue(targets.add(9, original))
        assertFalse(targets.add(10, beacon("first")))
        assertFalse(targets.add(11, beacon("")))
        assertTrue(targets.add(12, beacon("second")))
        assertSame(original, targets[9])
        assertNull(targets[10])
        targets.clear()
        assertNull(targets[9])
    }

    @Test
    fun onlyRecentSetupHotspotsAppear() {
        assertTrue(setupHotspot("SmartLife-A0F1", "[ESS]", 100))
        assertTrue(setupHotspot("Wipro_10ab", "[ESS][WPS]", 5000))
        assertFalse(setupHotspot("Other Wi-Fi", "[ESS]", 100))
        assertFalse(setupHotspot("SmartLife-A0F1", "[WPA2-PSK][ESS]", 100))
        assertFalse(setupHotspot("SL-BB12", "[ESS]", 46_000_000))
        assertFalse(setupHotspot("HomeMate-BA19", "[ESS]", -1))
        assertFalse(setupHotspot(null, null, 10))
    }

    @Test
    fun inventoryCountsNewIdsEvenWhenTotalIsUnchanged() {
        assertTrue(inventorySummary(setOf("one"), setOf("two")).startsWith("1 new device"))
        assertTrue(inventorySummary(setOf("one"), emptySet()).startsWith("No new devices"))
        assertTrue(inventorySummary(emptySet(), setOf("a", "b")).startsWith("2 new devices"))
    }

    @Test
    fun activationCarriesTheSelectedAdvertisementIntoTuya() {
        val scan =
            ScanDeviceBean().apply {
                uuid = "sample-uuid"
                address = "02:00:00:00:00:01"
                mac = "020000000001"
                productId = "test-product"
                deviceType = 301
                flag = 4
            }
        val config =
            comboConfiguration(scan, 123L, "sample-wifi", "sample-password", "sample-token")
        assertSame(scan, config.scanDeviceBean)
        assertEquals(scan.uuid, config.uuid)
        assertEquals(scan.deviceType, config.deviceType)
        assertEquals(scan.address, config.address)
        assertEquals(scan.mac, config.mac)
        assertEquals(scan.flag, config.flag)
        assertEquals(scan.productId, config.productId)
        assertEquals(123L, config.homeId)
        assertEquals("sample-wifi", config.ssid)
        assertEquals("sample-password", config.pwd)
        assertEquals("sample-token", config.token)
    }

    @Test
    fun discoveredAddressOnlyPlugCanEnterActivation() {
        val targets = ComboTargets()
        val scan =
            ScanDeviceBean().apply {
                uuid = "sample-uuid"
                deviceType = 301
                address = "02:00:00:00:00:AB"
            }
        assertTrue(targets.add(1, scan))
        val config =
            comboConfiguration(requireNotNull(targets[1]), 1L, "network", "password", "token")
        assertEquals(scan.address, config.address)
        assertSame(scan, config.scanDeviceBean)
        assertEquals(scan.uuid, config.uuid)
        assertNull(config.mac)
    }

    @Test
    fun explicitWifiScanCanOmitOptionalFields() {
        val scan =
            ScanDeviceBean().apply {
                uuid = "sample-uuid"
                configType = "config_type_wifi"
                mac = "020000000001"
            }
        val targets = ComboTargets()
        assertTrue(targets.add(7, scan))
        val config =
            comboConfiguration(requireNotNull(targets[7]), 1L, "network", "password", "token")
        assertEquals(scan.deviceType, config.deviceType)
        assertEquals(scan.mac, config.mac)
        assertNull(config.address)
    }

    @Test
    fun clearedOrReassignedScanCannotPairAnotherPlug() {
        val scan =
            ScanDeviceBean().apply {
                uuid = "first"
                deviceType = 301
            }
        val targets = ComboTargets()
        assertTrue(targets.add(1, scan))
        assertSame(scan, targets.target(1))
        scan.uuid = "second"
        assertThrows(NearbySetupFailure.ExpiredSelection::class.java) { targets.target(1) }
        assertFalse(targets.add(1, scan))
        assertTrue(targets.add(2, scan))
        targets.clear()
        assertThrows(NearbySetupFailure.ExpiredSelection::class.java) { targets.target(2) }
    }

    @Test
    fun invalidTargetsCannotStartPairing() {
        val scan =
            ScanDeviceBean().apply {
                uuid = "sample-uuid"
                deviceType = 301
                address = "02:00:00:00:00:01"
            }
        fun reject() {
            assertThrows(NearbySetupFailure.IncompleteScan::class.java) {
                comboConfiguration(scan, 1L, "network", "password", "token")
            }
        }
        scan.isbind = true
        reject()
        scan.isbind = false
        scan.uuid = ""
        reject()
        scan.uuid = "sample-uuid"
        scan.configType = "config_type_single"
        reject()
    }
}

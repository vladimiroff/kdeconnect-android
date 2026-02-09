/*
 * SPDX-FileCopyrightText: 2026 KDE Connect Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.backends.lan

import android.content.Context
import android.net.nsd.NsdManager
import android.net.wifi.WifiManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Before
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kde.kdeconnect.DeviceHost
import org.kde.kdeconnect.ui.CustomDevicesActivity
import java.net.InetAddress

class LanLinkProviderManualIpCheckTest {
    private lateinit var provider: LanLinkProvider

    @Before
    fun setUp() {
        val context = mockk<Context>(relaxed = true)
        val nsdManager = mockk<NsdManager>(relaxed = true)
        val wifiManager = mockk<WifiManager>(relaxed = true)
        val multicastLock = mockk<WifiManager.MulticastLock>(relaxed = true)

        every { context.applicationContext } returns context
        every { context.getSystemService(Context.NSD_SERVICE) } returns nsdManager
        every { context.getSystemService(Context.WIFI_SERVICE) } returns wifiManager
        every { wifiManager.createMulticastLock(any()) } returns multicastLock

        mockkStatic(CustomDevicesActivity::class)
        every { CustomDevicesActivity.getCustomDeviceList(any()) } returns arrayListOf()

        provider = LanLinkProvider(context)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    private fun customDevices(vararg hosts: String): ArrayList<DeviceHost> {
        return ArrayList(hosts.mapNotNull { DeviceHost.toDeviceHostOrNull(it) })
    }

    private fun isAllowedIncomingAddress(incoming: InetAddress): Boolean {
        val method = LanLinkProvider::class.java
            .getDeclaredMethod("isAllowedIncomingAddress", InetAddress::class.java)
        method.isAccessible = true
        return method.invoke(provider, incoming) as Boolean
    }

    @Test
    fun siteLocal_isAllowed_evenIfNotInCustomList() {
        val incoming = InetAddress.getByName("192.168.1.10")

        assertTrue(isAllowedIncomingAddress(incoming))
    }

    @Test
    fun linkLocal_isAllowed_evenIfNotInCustomList() {
        val incoming = InetAddress.getByName("169.254.10.20")

        assertTrue(isAllowedIncomingAddress(incoming))
    }

    @Test
    fun publicIp_inCustomList_isAllowed() {
        val incoming = InetAddress.getByName("100.80.1.2")
        every { CustomDevicesActivity.getCustomDeviceList(any()) } returns customDevices("100.80.1.2")

        assertTrue(isAllowedIncomingAddress(incoming))
    }

    @Test
    fun publicIp_notInCustomList_isRejected() {
        val incoming = InetAddress.getByName("100.80.1.2")
        every { CustomDevicesActivity.getCustomDeviceList(any()) } returns customDevices("100.80.1.3")

        assertFalse(isAllowedIncomingAddress(incoming))
    }

    @Test
    fun hostnameEntry_doesNotAllowPublicIp_whenLiteralMatchOnly() {
        val incoming = InetAddress.getByName("100.80.1.2")
        every { CustomDevicesActivity.getCustomDeviceList(any()) } returns customDevices("example-host")

        assertFalse(isAllowedIncomingAddress(incoming))
    }

    @Test
    fun broadcastEntry_doesNotAllowArbitraryPublicIp() {
        val incoming = InetAddress.getByName("8.8.8.8")
        every { CustomDevicesActivity.getCustomDeviceList(any()) } returns arrayListOf(DeviceHost.BROADCAST)

        assertFalse(isAllowedIncomingAddress(incoming))
    }
}

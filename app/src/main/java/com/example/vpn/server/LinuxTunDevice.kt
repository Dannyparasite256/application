package com.example.vpn.server

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Operating System Virtual Network Interface (TUN) integration.
 *
 * Linux Implementation Architecture:
 * - On Linux, a virtual TUN device is created by opening `/dev/net/tun` with `ioctl(fd, TUNSETIFF, IFF_TUN | IFF_NO_PI)`.
 * - For standalone Linux VPS server deployment, this class provides instructions and helper script generation
 *   for configuring IP forwarding, iptables NAT masquerading, and TUN interface attachment.
 * - On Android, the OS provides the TUN file descriptor via `VpnService.Builder.establish()`.
 */
object LinuxTunDevice {

    /**
     * Generates a complete Linux Bash setup script for configuring the host system for Java VPN.
     */
    fun generateLinuxSetupScript(config: ServerConfig, wanInterface: String = "eth0"): String {
        return buildString {
            appendLine("#!/usr/bin/env bash")
            appendLine("# ==================================================================")
            appendLine("# Java VPN Server - Linux System & Network Setup Script")
            appendLine("# ==================================================================")
            appendLine("set -e")
            appendLine()
            appendLine("echo \"[*] Enabling IPv4 Packet Forwarding in Linux Kernel...\"")
            appendLine("sysctl -w net.ipv4.ip_forward=1")
            appendLine("echo \"net.ipv4.ip_forward=1\" >> /etc/sysctl.d/99-javavpn.conf")
            appendLine()
            appendLine("echo \"[*] Creating TUN Interface '${config.tunDeviceName}'...\"")
            appendLine("ip tuntap add dev ${config.tunDeviceName} mode tun || true")
            appendLine("ip addr add ${config.virtualSubnet.substringBeforeLast(".")}.1/24 dev ${config.tunDeviceName} || true")
            appendLine("ip link set dev ${config.tunDeviceName} up mtu ${config.mtu}")
            appendLine()
            appendLine("echo \"[*] Configuring IPTables NAT Masquerading on WAN Interface '$wanInterface'...\"")
            appendLine("iptables -t nat -A POSTROUTING -s ${config.virtualSubnet}/24 -o $wanInterface -j MASQUERADE")
            appendLine("iptables -A FORWARD -m state --state RELATED,ESTABLISHED -j ACCEPT")
            appendLine("iptables -A FORWARD -s ${config.virtualSubnet}/24 -j ACCEPT")
            appendLine("iptables -A INPUT -p udp --dport ${config.listenPort} -j ACCEPT")
            appendLine()
            appendLine("echo \"[*] Saving Firewall Rules...\"")
            appendLine("if command -v netfilter-persistent &> /dev/null; then")
            appendLine("    netfilter-persistent save")
            appendLine("fi")
            appendLine()
            appendLine("echo \"[+] Linux Network Setup Complete!\"")
        }
    }

    /**
     * Generates a systemd service definition file for running Java VPN Server on Linux.
     */
    fun generateSystemdService(jarPath: String = "/opt/javavpn/javavpn-server.jar", configPath: String = "/etc/javavpn/server.conf"): String {
        return buildString {
            appendLine("[Unit]")
            appendLine("Description=Java VPN High-Performance Server Service")
            appendLine("After=network.target network-online.target")
            appendLine("Wants=network-online.target")
            appendLine()
            appendLine("[Service]")
            appendLine("Type=simple")
            appendLine("User=root")
            appendLine("WorkingDirectory=/opt/javavpn")
            appendLine("ExecStart=/usr/bin/java -Xms256m -Xmx1024m -XX:+UseG1GC -jar $jarPath server --config $configPath")
            appendLine("Restart=always")
            appendLine("RestartSec=5")
            appendLine("LimitNOFILE=65535")
            appendLine()
            appendLine("[Install]")
            appendLine("WantedBy=multi-user.target")
        }
    }
}

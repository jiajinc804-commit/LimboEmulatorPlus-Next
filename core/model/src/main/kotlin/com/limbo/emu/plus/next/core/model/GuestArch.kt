package com.limbo.emu.plus.next.core.model

import kotlinx.serialization.Serializable

/**
 * Supported QEMU guest architectures.
 */
@Serializable
enum class GuestArch(
    val displayName: String,
    val qemuBinary: String,
    val family: ArchFamily,
    val bitness: Int,
    val defaultMachine: String,
    val defaultCpu: String,
    val defaultVga: VgaAdapter,
    val defaultNic: String,
) {
    X86(
        displayName = "x86 (32-bit)",
        qemuBinary = "qemu-system-i386",
        family = ArchFamily.X86,
        bitness = 32,
        defaultMachine = "pc",
        defaultCpu = "qemu32",
        defaultVga = VgaAdapter.STD,
        defaultNic = "e1000",
    ),
    X86_64(
        displayName = "x86_64 (64-bit)",
        qemuBinary = "qemu-system-x86_64",
        family = ArchFamily.X86,
        bitness = 64,
        defaultMachine = "q35",
        defaultCpu = "qemu64",
        defaultVga = VgaAdapter.VIRTIO_GPU_PCI,
        defaultNic = "virtio-net-pci",
    ),
    ARM(
        displayName = "ARM (32-bit)",
        qemuBinary = "qemu-system-arm",
        family = ArchFamily.ARM,
        bitness = 32,
        defaultMachine = "virt",
        defaultCpu = "cortex-a15",
        defaultVga = VgaAdapter.VIRTIO_GPU_PCI,
        defaultNic = "virtio-net-pci",
    ),
    ARM64(
        displayName = "ARM64 / AArch64",
        qemuBinary = "qemu-system-aarch64",
        family = ArchFamily.ARM,
        bitness = 64,
        defaultMachine = "virt",
        defaultCpu = "cortex-a72",
        defaultVga = VgaAdapter.VIRTIO_GPU_PCI,
        defaultNic = "virtio-net-pci",
    ),
    PPC(
        displayName = "PowerPC (32-bit)",
        qemuBinary = "qemu-system-ppc",
        family = ArchFamily.PPC,
        bitness = 32,
        defaultMachine = "mac99",
        defaultCpu = "G4",
        defaultVga = VgaAdapter.STD,
        defaultNic = "rtl8139",
    ),
    PPC64(
        displayName = "PowerPC 64",
        qemuBinary = "qemu-system-ppc64",
        family = ArchFamily.PPC,
        bitness = 64,
        defaultMachine = "pseries",
        defaultCpu = "power9",
        defaultVga = VgaAdapter.STD,
        defaultNic = "virtio-net-pci",
    ),
    SPARC(
        displayName = "SPARC (32-bit)",
        qemuBinary = "qemu-system-sparc",
        family = ArchFamily.SPARC,
        bitness = 32,
        defaultMachine = "SS-5",
        defaultCpu = "default",
        defaultVga = VgaAdapter.CG3,
        defaultNic = "lance",
    ),
    SPARC64(
        displayName = "SPARC64",
        qemuBinary = "qemu-system-sparc64",
        family = ArchFamily.SPARC,
        bitness = 64,
        defaultMachine = "sun4u",
        defaultCpu = "TI UltraSparc IIi",
        defaultVga = VgaAdapter.STD,
        defaultNic = "ne2k_pci",
    ),
}

@Serializable
enum class ArchFamily(val label: String) {
    X86("x86"),
    ARM("ARM"),
    PPC("PowerPC"),
    SPARC("SPARC"),
}

@Serializable
enum class DisplayBackend(val displayName: String, val qemuArg: String) {
    SDL("SDL (Direct Surface)", "sdl"),
    VNC("VNC (Local Socket)", "vnc"),
    NOGRAPHIC("Headless / Serial", "none"),
}

@Serializable
enum class VgaAdapter(val label: String, val qemuValue: String) {
    STD("Standard VGA (std)", "std"),
    VIRTIO("VirtIO VGA", "virtio"),
    VIRTIO_GPU_PCI("VirtIO GPU PCI", "virtio-gpu-pci"),
    CIRRUS("Cirrus Logic", "cirrus"),
    VMWARE("VMware SVGA", "vmware"),
    RAMFB("RAMFB (UEFI/ARM)", "ramfb"),
    CG3("Sun CG3 (SPARC)", "cg3"),
    NOGRAPHIC("None / Serial Only", "none"),
}

@Serializable
enum class SoundCard(val label: String, val qemuValue: String) {
    NONE("Disabled", "none"),
    HDA("Intel HDA", "hda"),
    AC97("Intel AC97", "ac97"),
    ES1370("Ensoniq ES1370", "es1370"),
    SB16("Sound Blaster 16", "sb16"),
    ADLIB("AdLib FM", "adlib"),
    PCSPK("PC Speaker", "pcspk"),
}

@Serializable
enum class MouseDevice(val label: String, val qemuValue: String) {
    USB_TABLET("USB Tablet (Absolute)", "usb-tablet"),
    USB_MOUSE("USB Mouse (Relative)", "usb-mouse"),
    PS2("PS/2 Mouse", "ps2"),
}

@Serializable
enum class UsbController(val label: String, val qemuValue: String) {
    NONE("Disabled", "none"),
    XHCI("QEMU xHCI (USB 3.0)", "qemu-xhci"),
    EHCI("USB EHCI (USB 2.0)", "usb-ehci"),
    OHCI("USB OHCI (USB 1.1)", "pci-ohci"),
}

@Serializable
enum class NetworkMode(val label: String) {
    NONE("Disabled"),
    USER("User-mode (SLIRP NAT)"),
}

@Serializable
enum class BootDevice(val label: String, val orderCode: String) {
    AUTO("Default (Disk → CD → Net)", "cdn"),
    HDD("Hard Disk First (c)", "c"),
    CDROM("CD-ROM / ISO First (d)", "d"),
    FLOPPY("Floppy First (a)", "a"),
    NETWORK("Network PXE (n)", "n"),
}

@Serializable
enum class AccelMode(val label: String, val qemuArg: String) {
    TCG("TCG (Software JIT)", "tcg"),
    TCG_MULTI("TCG Multi-threaded (MTTCG)", "tcg,thread=multi"),
    KVM("KVM (Hardware Virtualization)", "kvm"),
}

/**
 * Curated hardware catalogs per guest architecture family.
 */
object ArchitectureCatalog {

    fun cpuModels(arch: GuestArch): List<String> = when (arch) {
        GuestArch.X86 -> listOf("default", "qemu32", "pentium", "pentium2", "pentium3", "coreduo", "n270", "athlon", "max")
        GuestArch.X86_64 -> listOf("default", "qemu64", "core2duo", "Nehalem", "SandyBridge", "Haswell", "Skylake-Client", "EPYC", "max", "host")
        GuestArch.ARM -> listOf("default", "arm926", "arm1176", "cortex-a7", "cortex-a8", "cortex-a9", "cortex-a15", "max")
        GuestArch.ARM64 -> listOf("default", "cortex-a53", "cortex-a57", "cortex-a72", "neoverse-n1", "max", "host")
        GuestArch.PPC -> listOf("default", "G3", "G4", "750", "7400", "7450", "604e", "e500")
        GuestArch.PPC64 -> listOf("default", "power8", "power9", "power10", "max")
        GuestArch.SPARC -> listOf("default", "Fujitsu MB86904", "TI MicroSparc II", "TI SuperSparc II")
        GuestArch.SPARC64 -> listOf("default", "TI UltraSparc IIi", "TI UltraSparc III", "Fujitsu Sparc64 V")
    }

    fun machineTypes(arch: GuestArch): List<String> = when (arch) {
        GuestArch.X86 -> listOf("default", "pc", "isapc", "q35")
        GuestArch.X86_64 -> listOf("default", "q35", "pc")
        GuestArch.ARM -> listOf("virt", "raspi2b", "realview-pbx-a9", "vexpress-a9", "vexpress-a15", "versatilepb")
        GuestArch.ARM64 -> listOf("virt", "raspi3b", "raspi4b", "sbsa-ref")
        GuestArch.PPC -> listOf("mac99", "g3beige", "bamboo", "mpc8544ds", "ppce500")
        GuestArch.PPC64 -> listOf("pseries", "powernv9", "mac99")
        GuestArch.SPARC -> listOf("SS-5", "SS-10", "SS-20", "LX", "Voyager")
        GuestArch.SPARC64 -> listOf("sun4u", "sun4v", "niagara")
    }

    fun vgaOptions(arch: GuestArch): List<VgaAdapter> = when (arch.family) {
        ArchFamily.X86 -> listOf(
            VgaAdapter.VIRTIO_GPU_PCI,
            VgaAdapter.STD,
            VgaAdapter.VIRTIO,
            VgaAdapter.CIRRUS,
            VgaAdapter.VMWARE,
            VgaAdapter.RAMFB,
            VgaAdapter.NOGRAPHIC,
        )
        ArchFamily.ARM -> listOf(
            VgaAdapter.VIRTIO_GPU_PCI,
            VgaAdapter.RAMFB,
            VgaAdapter.STD,
            VgaAdapter.NOGRAPHIC,
        )
        ArchFamily.PPC -> listOf(
            VgaAdapter.STD,
            VgaAdapter.VIRTIO_GPU_PCI,
            VgaAdapter.NOGRAPHIC,
        )
        ArchFamily.SPARC -> listOf(
            VgaAdapter.CG3,
            VgaAdapter.STD,
            VgaAdapter.NOGRAPHIC,
        )
    }

    fun nicModels(arch: GuestArch): List<String> = when (arch.family) {
        ArchFamily.X86 -> listOf("virtio-net-pci", "e1000", "rtl8139", "pcnet", "ne2k_pci")
        ArchFamily.ARM -> listOf("virtio-net-pci", "e1000", "smc91c111", "lan9118", "cadence_gem")
        ArchFamily.PPC -> listOf("rtl8139", "e1000", "virtio-net-pci", "sungem")
        ArchFamily.SPARC -> listOf("lance", "ne2k_pci", "pcnet")
    }
}

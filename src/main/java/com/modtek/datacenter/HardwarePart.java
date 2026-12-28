package com.modtek.datacenter;

import javax.annotation.Nullable;

import net.minecraft.world.item.ItemStack;

/**
 * Todas as pecas de hardware da Era 3 e suas specs. {@code capacity} = GB (RAM, VRAM, disco) ou pontuacao de CPU;
 * {@code fe} = FE/t que a peca puxa ligada; {@code heat} = calor por tick no rack/gabinete.
 */
public enum HardwarePart {
    SILICON_WAFER("silicon_wafer", Type.WAFER, 0, 0, 0, 0f, null),
    MOTHERBOARD("motherboard_item", Type.MOTHERBOARD, 1, 0, 20, 0.3f, null),
    PC_CPU_COOLER("pc_cpu_cooler", Type.CPU_COOLER, 1, 0, 3, 0f, null),
    PC_PSU("pc_psu", Type.PSU, 1, 0, 0, 0f, null),

    CPU_TIER1("cpu_tier1", Type.CPU, 1, 10, 40, 1.0f, "3.2 GHz"),
    CPU_TIER2("cpu_tier2", Type.CPU, 2, 40, 120, 2.0f, "Quantum Core"),

    RAM_16GB("ram_16gb", Type.RAM, 1, 16, 5, 0.2f, null),
    RAM_32GB("ram_32gb", Type.RAM, 2, 32, 10, 0.25f, null),
    RAM_64GB("ram_64gb", Type.RAM, 2, 64, 12, 0.3f, null),
    RAM_128GB("ram_128gb", Type.RAM, 3, 128, 20, 0.4f, "DDR5"),
    RAM_256GB("ram_256gb", Type.RAM, 4, 256, 30, 0.5f, "High-Speed"),
    RAM_512GB("ram_512gb", Type.RAM, 5, 512, 50, 0.7f, "Quantum RAM"),

    GPU_16GB("gpu_16gb", Type.GPU, 1, 16, 60, 1.5f, null),
    GPU_32GB("gpu_32gb", Type.GPU, 2, 32, 100, 2.0f, null),
    GPU_64GB("gpu_64gb", Type.GPU, 3, 64, 160, 2.8f, null),
    GPU_128GB("gpu_128gb", Type.GPU, 4, 128, 240, 3.6f, null),
    GPU_256GB("gpu_256gb", Type.GPU, 5, 256, 360, 4.8f, "Enterprise Tensor"),
    GPU_512GB("gpu_512gb", Type.GPU, 6, 512, 500, 6.0f, "Quantum Cluster"),

    DRIVE_500GB("drive_500gb", Type.DRIVE, 1, 500, 5, 0.1f, "HDD"),
    DRIVE_1TB("drive_1tb", Type.DRIVE, 2, 1_000, 8, 0.1f, "SSD SATA"),
    DRIVE_5TB("drive_5tb", Type.DRIVE, 3, 5_000, 12, 0.15f, "M.2 NVMe"),
    DRIVE_10TB("drive_10tb", Type.DRIVE, 4, 10_000, 20, 0.2f, "M.2 PCIe 5.0"),
    DRIVE_50TB("drive_50tb", Type.DRIVE, 5, 50_000, 40, 0.3f, "Quantum Crystal");

    public enum Type { WAFER, MOTHERBOARD, CPU_COOLER, PSU, CPU, RAM, GPU, DRIVE }

    public final String id;
    public final Type type;
    public final int tier, capacity, fe;
    public final float heat;
    @Nullable
    public final String label;

    HardwarePart(String id, Type type, int tier, int capacity, int fe, float heat, @Nullable String label) {
        this.id = id;
        this.type = type;
        this.tier = tier;
        this.capacity = capacity;
        this.fe = fe;
        this.heat = heat;
        this.label = label;
    }

    @Nullable
    public static HardwarePart of(ItemStack stack) {
        return stack.getItem() instanceof HardwareItem h ? h.part() : null;
    }

    public static boolean is(ItemStack stack, Type type) {
        HardwarePart p = of(stack);
        return p != null && p.type == type;
    }

    /** "512 GB", "5 TB". */
    public static String gb(long gb) {
        return gb >= 1000 ? (gb % 1000 == 0 ? gb / 1000 + " TB" : String.format("%.1f TB", gb / 1000.0)) : gb + " GB";
    }
}

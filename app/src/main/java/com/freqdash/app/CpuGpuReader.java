package com.freqdash.app;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.InputStream;

/**
 * 读取内核节点上的 CPU / GPU 当前频率。
 * CPU: /sys/devices/system/cpu/cpuN/cpufreq/{scaling,cpuinfo}_cur_freq (kHz)
 * GPU: /sys/class/devfreq/*/cur_freq 优先，高通 kgsl 节点兜底。
 * 节点不可读时走 su 进程 cat 兜底（App 内 root 通道）。
 */
public class CpuGpuReader {

    public static class Snapshot {
        public Double cpuGHz;
        public Integer gpuMHz;
    }

    private static final String[] CPU_CUR = {"scaling_cur_freq", "cpuinfo_cur_freq"};

    public Snapshot read() {
        Snapshot s = new Snapshot();
        s.cpuGHz = readCpuGHz();
        s.gpuMHz = readGpuMHz();
        return s;
    }

    private Double readCpuGHz() {
        long maxKhz = -1;
        File[] cpus = new File("/sys/devices/system/cpu").listFiles();
        if (cpus == null) return null;
        for (File cpu : cpus) {
            if (!cpu.getName().matches("cpu\\d+")) continue;
            File dir = new File(cpu, "cpufreq");
            for (String f : CPU_CUR) {
                Long v = readLong(new File(dir, f));
                if (v != null && v > maxKhz) maxKhz = v;
            }
        }
        if (maxKhz <= 0) return null;
        return maxKhz / 1_000_000.0;
    }

    private Integer readGpuMHz() {
        File devfreq = new File("/sys/class/devfreq");
        File[] nodes = devfreq.listFiles();
        if (nodes != null) {
            for (File n : nodes) {
                String lc = n.getName().toLowerCase();
                if (lc.matches(".*(gpu|mali|immortalis|img|rogue|powervr|geomean).*")) {
                    Long v = readLong(new File(n, "cur_freq"));
                    if (v != null) return devfreqToMhz(v);
                }
            }
        }
        File kgsl = new File("/sys/class/kgsl/kgsl-3d0");
        Long v = readLong(new File(kgsl, "gpu_cur_freq"));
        if (v == null) v = readLong(new File(kgsl, "gpuclk_avg"));
        if (v != null) return (int) Math.max(0, v / 1000);
        return null;
    }

    private int devfreqToMhz(long raw) {
        if (raw >= 1_000_000L) return (int) (raw / 1_000_000L);
        return (int) (raw / 1000);
    }

    private Long readLong(File f) {
        String t = readText(f);
        if (t == null) return null;
        try {
            String first = t.split("\\s+")[0];
            return Long.parseLong(first);
        } catch (Exception e) {
            return null;
        }
    }

    private String readText(File f) {
        if (!f.exists()) return null;
        if (!f.canRead()) return readTextViaRoot(f.getAbsolutePath());
        StringBuilder sb = new StringBuilder();
        FileInputStream fis = null;
        try {
            fis = new FileInputStream(f);
            byte[] buf = new byte[256];
            int n;
            while ((n = fis.read(buf)) != -1) sb.append(new String(buf, 0, n));
        } catch (IOException e) {
            return null;
        } finally {
            if (fis != null) try { fis.close(); } catch (IOException ignore) {}
        }
        return sb.toString().trim();
    }

    private String readTextViaRoot(String path) {
        Process p = null;
        try {
            p = Runtime.getRuntime().exec("su");
            OutputStream os = p.getOutputStream();
            os.write(("cat " + path + "\n").getBytes());
            os.flush();
            InputStream is = p.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[256];
            int n;
            while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
            p.waitFor();
            return bos.toString().trim();
        } catch (Exception e) {
            return null;
        } finally {
            if (p != null) p.destroy();
        }
    }
}

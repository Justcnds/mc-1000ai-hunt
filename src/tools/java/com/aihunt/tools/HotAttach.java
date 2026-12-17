package com.aihunt.tools;

import com.sun.tools.attach.VirtualMachine;
import com.sun.tools.attach.VirtualMachineDescriptor;

import java.io.File;

public final class HotAttach {
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: HotAttach <pid|auto> <shellAgentJar> [hotJar]");
            System.exit(1);
        }
        String target = args[0];
        File agentJar = new File(args[1]).getAbsoluteFile();
        String hotArg = args.length >= 3 ? new File(args[2]).getAbsolutePath() : "";

        if (!agentJar.exists()) {
            System.err.println("Agent JAR not found: " + agentJar);
            System.exit(2);
        }

        String pid = target;
        if ("auto".equalsIgnoreCase(target)) {
            pid = null;
            for (VirtualMachineDescriptor desc : VirtualMachine.list()) {
                String dn = desc.displayName();
                if (dn != null && (dn.contains("KnotClient") || dn.contains("KnotServer") || dn.contains("net.fabricmc.loader"))) {
                    pid = desc.id();
                    System.out.println("Found Fabric JVM pid=" + pid + " (" + dn + ")");
                    break;
                }
            }
            if (pid == null) {
                System.err.println("No running Fabric JVM found.");
                System.exit(3);
            }
        }

        VirtualMachine vm = VirtualMachine.attach(pid);
        try {
            vm.loadAgent(agentJar.getAbsolutePath(), hotArg);
            System.out.println("Triggered hot reload on pid=" + pid + " with " + hotArg);
        } finally {
            vm.detach();
        }
    }
}

package com.aihunt.shell;

import net.fabricmc.loader.api.FabricLoader;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.instrument.Instrumentation;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class AiHuntAgent {
    private static volatile ChildFirstHotLoader currentLoader;

    public static void premain(String args, Instrumentation inst) {
        loadFromPathOrDefault(args);
    }

    public static void agentmain(String args, Instrumentation inst) {
        if (inst != null) {
            for (Class<?> c : inst.getAllLoadedClasses()) {
                if ("com.aihunt.shell.AiHuntAgent".equals(c.getName())
                        && c.getClassLoader() != AiHuntAgent.class.getClassLoader()) {
                    try {
                        c.getMethod("loadFromPathOrDefault", String.class).invoke(null, (Object) args);
                        return;
                    } catch (Throwable t) {
                        t.printStackTrace();
                    }
                }
            }
        }
        loadFromPathOrDefault(args);
    }

    public static synchronized boolean loadFromPathOrDefault(String pathArg) {
        try {
            Path hotPath;
            if (pathArg != null && !pathArg.isBlank()) {
                hotPath = Path.of(pathArg.trim());
            } else {
                hotPath = FabricLoader.getInstance().getConfigDir()
                        .resolve("mc-1000ai-hunt")
                        .resolve("hot.jar");
            }
            if (!Files.isRegularFile(hotPath)) {
                System.err.println("[1000AI] hot.jar not found at " + hotPath);
                return false;
            }
            return reloadJar(hotPath);
        } catch (Throwable t) {
            t.printStackTrace();
            return false;
        }
    }

    public static synchronized boolean reloadJar(Path sourceJar) throws Exception {
        Path tempDir = FabricLoader.getInstance().getConfigDir().resolve("mc-1000ai-hunt").resolve("tmp");
        Files.createDirectories(tempDir);
        cleanupOldTempJars(tempDir);

        Path copyJar = tempDir.resolve("hot-" + System.currentTimeMillis() + ".jar");
        Files.copy(sourceJar, copyJar, StandardCopyOption.REPLACE_EXISTING);

        HotEngine prevEngine = AiHuntBridge.engine();
        String snapshot = "";
        try {
            snapshot = prevEngine.exportSnapshot();
        } catch (Throwable t) {
            t.printStackTrace();
        }

        ClassLoader parent = AiHuntBridge.class.getClassLoader();
        ChildFirstHotLoader nextLoader = new ChildFirstHotLoader(new URL[]{copyJar.toUri().toURL()}, parent);

        Class<?> implClass = Class.forName("com.aihunt.hot.HotEngineImpl", true, nextLoader);
        HotEngine nextEngine = (HotEngine) implClass.getDeclaredConstructor().newInstance();

        AiHuntBridge.setEngine(nextEngine);
        if (snapshot != null && !snapshot.isEmpty()) {
            try {
                nextEngine.importSnapshot(snapshot);
            } catch (Throwable t) {
                t.printStackTrace();
            }
        }
        nextEngine.onHotLoaded(AiHuntBridge.SERVER);

        ChildFirstHotLoader oldLoader = currentLoader;
        currentLoader = nextLoader;
        if (oldLoader != null) {
            try {
                oldLoader.close();
            } catch (IOException ignored) {
            }
        }
        System.out.println("[1000AI] Hot engine loaded from " + sourceJar);
        return true;
    }

    private static void cleanupOldTempJars(Path tempDir) {
        File[] files = tempDir.toFile().listFiles((d, name) -> name.startsWith("hot-") && name.endsWith(".jar"));
        if (files == null) return;
        for (File f : files) {
            try {
                f.delete();
            } catch (Throwable ignored) {
            }
        }
    }

    public static final class ChildFirstHotLoader extends URLClassLoader {
        static {
            registerAsParallelCapable();
        }

        public ChildFirstHotLoader(URL[] urls, ClassLoader parent) {
            super(urls, parent);
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> loaded = findLoadedClass(name);
                if (loaded == null) {
                    if (name.startsWith("com.aihunt.hot.")) {
                        try {
                            loaded = findClass(name);
                        } catch (ClassNotFoundException ignored) {
                        }
                    }
                    if (loaded == null) {
                        loaded = getParent().loadClass(name);
                    }
                }
                if (resolve) {
                    resolveClass(loaded);
                }
                return loaded;
            }
        }

        @Override
        public InputStream getResourceAsStream(String name) {
            URL url = findResource(name);
            if (url != null) {
                try {
                    return url.openStream();
                } catch (IOException ignored) {
                }
            }
            return super.getResourceAsStream(name);
        }
    }
}

package de.codemorra.sheeper.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;

/**
 * Tells whether a shader pack is in use, through OptiFine (also its internal shader) or Oculus, without requiring
 * either on the classpath (D180). Shader packs draw some arena effects their own way, such as light shafts; OptiFine's
 * internal shader, which looks like vanilla, does not count as one.
 */
final class ShaderPacks {
    /** OptiFine's name of its internal shader, which loads like a shader pack. */
    private static final String OPTIFINE_INTERNAL = "(internal)";
    @Nullable
    private static OculusAccess oculus = findOculus();
    @Nullable
    private static Field optiFinePackName = findOptiFinePackName();

    private ShaderPacks() {
    }

    /** Returns whether OptiFine, other than with its internal shader, or Oculus renders with a shader pack right now. */
    static boolean inUse() {
        return OptiFineShaderDepth.isActive() && !optiFineInternal() || oculusInUse();
    }

    /** Returns whether OptiFine renders with its internal shader right now, which loads like a shader pack. */
    static boolean optiFineInternal() {
        if (optiFinePackName == null) {
            return false;
        }
        try {
            return OPTIFINE_INTERNAL.equals(optiFinePackName.get(null));
        } catch (IllegalAccessException | RuntimeException exception) {
            optiFinePackName = null;
            SheeperMod.LOGGER.warn("Could not read OptiFine's shader pack name", exception);
            return false;
        }
    }

    @Nullable
    private static Field findOptiFinePackName() {
        try {
            return Class.forName("net.optifine.shaders.Shaders", false, ShaderPacks.class.getClassLoader())
                    .getField("currentShaderName");
        } catch (ClassNotFoundException exception) {
            return null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            SheeperMod.LOGGER.warn("Could not find OptiFine's shader pack name", exception);
            return null;
        }
    }

    private static boolean oculusInUse() {
        if (oculus == null) {
            return false;
        }
        try {
            return (boolean) oculus.inUse().invoke(oculus.api());
        } catch (ReflectiveOperationException | RuntimeException exception) {
            disable(exception);
            return false;
        }
    }

    @Nullable
    private static OculusAccess findOculus() {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi", false,
                    ShaderPacks.class.getClassLoader());
            Object instance = api.getMethod("getInstance").invoke(null);
            return new OculusAccess(instance, api.getMethod("isShaderPackInUse"));
        } catch (ClassNotFoundException exception) {
            return null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            disable(exception);
            return null;
        }
    }

    private static void disable(Throwable exception) {
        oculus = null;
        SheeperMod.LOGGER.warn("Could not ask Oculus whether a shader pack is in use", exception);
    }

    private record OculusAccess(Object api, Method inUse) {
    }
}

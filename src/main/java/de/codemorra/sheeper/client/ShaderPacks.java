package de.codemorra.sheeper.client;

import java.lang.reflect.Method;

import javax.annotation.Nullable;

import de.codemorra.sheeper.SheeperMod;

/**
 * Tells whether a shader pack is in use, through OptiFine (also its internal shader) or Oculus, without requiring
 * either on the classpath (D180). Shader packs draw some arena effects their own way, such as light shafts.
 */
final class ShaderPacks {
    @Nullable
    private static OculusAccess oculus = findOculus();

    private ShaderPacks() {
    }

    /** Returns whether OptiFine or Oculus renders the world with a shader pack right now. */
    static boolean inUse() {
        return OptiFineShaderDepth.isActive() || oculusInUse();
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

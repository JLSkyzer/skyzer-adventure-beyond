package fr.eriniumgroup.skyzer.gametest;

import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * Appels par leur nom, pour les essais joués dans le pack : ses mods ne sont pas des dépendances de compilation. Une méthode
 * introuvable lève une exception : l'essai est alors « non joué », jamais réussi par erreur. Seulement pour des noms propres
 * aux mods : ceux de Minecraft changent dans le jar livré.
 */
public final class Reflect {

    private Reflect() {}

    public static Class<?> type(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("classe absente : " + name, e);
        }
    }

    public static Object make(String type, Object... args) {
        for (Constructor<?> c : type(type).getDeclaredConstructors()) {
            if (accepts(c, args)) {
                c.setAccessible(true);
                try {
                    return c.newInstance(args);
                } catch (ReflectiveOperationException e) {
                    throw failure(type, e);
                }
            }
        }
        throw new IllegalStateException("constructeur absent : " + type + Arrays.toString(args));
    }

    /** @param target objet, ou {@link Class} pour une méthode statique */
    public static Object call(Object target, String name, Object... args) {
        Class<?> from = target instanceof Class<?> c ? c : target.getClass();
        for (Class<?> c = from; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name) && !m.isBridge() && accepts(m, args)) {
                    m.setAccessible(true);
                    try {
                        return m.invoke(target instanceof Class<?> ? null : target, args);
                    } catch (ReflectiveOperationException e) {
                        throw failure(name, e);
                    }
                }
            }
        }
        throw new IllegalStateException("méthode absente : " + from.getName() + "." + name + Arrays.toString(args));
    }

    /** Méthode déclarée par une interface, quel que soit le nom que porte sa version greffée. */
    public static Object on(Class<?> api, Object target, String name, Object... args) {
        for (Method m : api.getMethods()) {
            if (m.getName().equals(name) && accepts(m, args)) {
                try {
                    return m.invoke(target, args);
                } catch (ReflectiveOperationException e) {
                    throw failure(name, e);
                }
            }
        }
        throw new IllegalStateException("méthode absente : " + api.getName() + "." + name);
    }

    public static Object get(Object target, String name) {
        try {
            return field(target, name).get(target instanceof Class<?> ? null : target);
        } catch (IllegalAccessException e) {
            throw failure(name, e);
        }
    }

    public static void set(Object target, String name, Object value) {
        try {
            field(target, name).set(target instanceof Class<?> ? null : target, value);
        } catch (IllegalAccessException e) {
            throw failure(name, e);
        }
    }

    private static Field field(Object target, String name) {
        Class<?> from = target instanceof Class<?> c ? c : target.getClass();
        for (Class<?> c = from; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
                // plus haut dans la hiérarchie
            }
        }
        throw new IllegalStateException("champ absent : " + from.getName() + "." + name);
    }

    private static RuntimeException failure(String what, Exception e) {
        return new IllegalStateException(what, e instanceof InvocationTargetException t ? t.getCause() : e);
    }

    private static boolean accepts(Executable e, Object[] args) {
        Class<?>[] types = e.getParameterTypes();
        if (types.length != args.length) {
            return false;
        }
        for (int i = 0; i < types.length; i++) {
            Class<?> t = types[i];
            if (args[i] == null ? t.isPrimitive() : !(t.isPrimitive() ? java.lang.invoke.MethodType.methodType(t).wrap().returnType() : t).isInstance(args[i])) {
                return false;
            }
        }
        return true;
    }
}

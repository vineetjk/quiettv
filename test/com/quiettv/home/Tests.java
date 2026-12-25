package com.quiettv.home;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/** A tiny test runner: runs every static void test*() method of the test classes below. */
public final class Tests {
    private static final Class<?>[] CLASSES = {ThemeTest.class, WidgetTextTest.class};

    public static void main(String[] args) throws Exception {
        int run = 0, failed = 0;
        for (Class<?> c : CLASSES) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().startsWith("test") || !Modifier.isStatic(m.getModifiers())) continue;
                run++;
                try {
                    m.invoke(null);
                    System.out.println("ok    " + c.getSimpleName() + "." + m.getName());
                } catch (InvocationTargetException e) {
                    failed++;
                    System.out.println("FAIL  " + c.getSimpleName() + "." + m.getName() + ": " + e.getCause());
                }
            }
        }
        System.out.println(run + " tests, " + failed + " failed");
        if (failed > 0 || run == 0) System.exit(1);
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    static void same(Object want, Object got) {
        if (want == null ? got != null : !want.equals(got)) throw new AssertionError("wanted <" + want + "> but got <" + got + ">");
    }
}

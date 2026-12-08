package com.ultikits.ultitools.kotlin;

/** A Java class shaped like a Kotlin object, used to prove detection requires Kotlin metadata. */
public final class JavaSingleton {

    public static final JavaSingleton INSTANCE = new JavaSingleton();

    private JavaSingleton() {
    }
}

package dev.archetypes.example.persistence.testing;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

/**
 * Wraps a JPA-backed manager so that every call is followed by a flush and a clear of the persistence context: the
 * next call reads everything from the tables. Lets a test written for an in-memory manager run unchanged against the
 * database and still prove that nothing survives only in memory.
 */
public final class Reloading {

    private Reloading() {}

    public static <T> T everyCall(Class<T> type, T target, TestEntityManager entityManager) {
        Object proxy = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (self, method, args) -> {
            try {
                return method.invoke(target, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            } finally {
                entityManager.flush();
                entityManager.clear();
            }
        });
        return type.cast(proxy);
    }
}

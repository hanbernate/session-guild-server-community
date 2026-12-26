package io.github.hanbernate.guild.server.application.service;

import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.type.filter.TypeFilter;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Finds the racing lane's implementation of a pure service contract without
 * naming any implementation class: the test classpath is scanned for a
 * concrete class assignable to the interface and instantiated directly (or
 * through a throw-away context when it declares constructor dependencies).
 *
 * <p>When no implementation exists yet the contract test fails with an
 * explicit message instead of silently skipping, so CR sees exactly which
 * service behaviours are still unimplemented.</p>
 */
public final class ServiceImplementations {

    private static final String BASE_PACKAGE = "io.github.hanbernate.guild.server";
    private static final Map<Class<?>, Object> CACHE = new ConcurrentHashMap<>();

    private ServiceImplementations() {
    }

    @SuppressWarnings("unchecked")
    public static <T> T require(Class<T> contract) {
        return (T) CACHE.computeIfAbsent(contract, ServiceImplementations::instantiate);
    }

    /**
     * Instantiates the discovered implementation with explicitly supplied
     * constructor dependencies (datasource, templates, mappers …), so a port
     * implementation can be exercised without a Spring context.
     */
    public static <T> T with(Class<T> contract, Map<Class<?>, Object> dependencies) {
        Class<?> implementation = findImplementation(contract);
        if (implementation == null) {
            throw new AssertionError("no implementation of " + contract.getName()
                    + " is on the test classpath yet; the racing lane must provide one"
                    + " before this contract test can run");
        }
        java.util.List<Constructor<?>> constructors = new ArrayList<>(List.of(
                implementation.getDeclaredConstructors()));
        constructors.sort((left, right) ->
                Integer.compare(right.getParameterCount(), left.getParameterCount()));
        for (Constructor<?> constructor : constructors) {
            Class<?>[] parameterTypes = constructor.getParameterTypes();
            Object[] arguments = new Object[parameterTypes.length];
            boolean resolvable = true;
            for (int i = 0; i < parameterTypes.length; i++) {
                Class<?> wanted = parameterTypes[i];
                Object supplied = null;
                for (Map.Entry<Class<?>, Object> dependency : dependencies.entrySet()) {
                    if (wanted.isInstance(dependency.getValue())) {
                        supplied = dependency.getValue();
                        break;
                    }
                }
                if (supplied == null) {
                    resolvable = false;
                    break;
                }
                arguments[i] = supplied;
            }
            if (!resolvable) {
                continue;
            }
            try {
                constructor.setAccessible(true);
                return contract.cast(constructor.newInstance(arguments));
            } catch (Exception failure) {
                throw new AssertionError("cannot instantiate " + implementation.getName()
                        + " with the supplied dependencies: " + failure, failure);
            }
        }
        throw new AssertionError("no constructor of " + implementation.getName()
                + " can be satisfied by the supplied dependency types "
                + dependencies.keySet());
    }

    private static Object instantiate(Class<?> contract) {
        Class<?> implementation = findImplementation(contract);
        if (implementation == null) {
            throw new AssertionError("no implementation of " + contract.getName()
                    + " is on the test classpath yet; the racing lane must provide one"
                    + " before this contract test can run");
        }
        try {
            Constructor<?> constructor = implementation.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (NoSuchMethodException noNoArgConstructor) {
            try (GenericApplicationContext context = new GenericApplicationContext()) {
                RootBeanDefinition definition = new RootBeanDefinition(implementation);
                definition.setAutowireMode(RootBeanDefinition.AUTOWIRE_CONSTRUCTOR);
                context.registerBeanDefinition(implementation.getName(), definition);
                context.refresh();
                return context.getBean(implementation);
            } catch (Exception failure) {
                throw new AssertionError("implementation " + implementation.getName()
                        + " needs dependencies this unit test cannot supply: " + failure, failure);
            }
        } catch (Exception failure) {
            throw new AssertionError("cannot instantiate " + implementation.getName()
                    + ": " + failure, failure);
        }
    }

    private static Class<?> findImplementation(Class<?> contract) {
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false);
        ResourceLoader loader = new PathMatchingResourcePatternResolver();
        scanner.setResourceLoader(loader);
        TypeFilter assignable = (metadataReader, metadataReaderFactory) -> {
            try {
                Class<?> candidate = Class.forName(metadataReader.getClassMetadata().getClassName(),
                        false, ServiceImplementations.class.getClassLoader());
                return contract.isAssignableFrom(candidate)
                        && !candidate.isInterface()
                        && !Modifier.isAbstract(candidate.getModifiers())
                        && !candidate.isAnonymousClass();
            } catch (ClassNotFoundException | LinkageError failure) {
                return false;
            }
        };
        scanner.addIncludeFilter(assignable);

        List<String> names = new ArrayList<>();
        for (var definition : scanner.findCandidateComponents(BASE_PACKAGE)) {
            names.add(definition.getBeanClassName());
        }
        if (names.isEmpty()) {
            return null;
        }
        Collections.sort(names);
        try {
            return Class.forName(names.get(0), false,
                    ServiceImplementations.class.getClassLoader());
        } catch (ClassNotFoundException failure) {
            throw new AssertionError(failure);
        }
    }
}

package com.zoho.deluge.langserver.v1.compiler.application.symboltable;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Collections;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class LinkNameMap<V> extends AbstractMap<String, V> {

    private final ConcurrentHashMap<String, Map.Entry<String, V>> entries = new ConcurrentHashMap<>();

    public static Set<String> newSet() {
        return Collections.newSetFromMap(new LinkNameMap<>());
    }

    public static String fold(String name) {
        return name == null ? null : name.toLowerCase(Locale.ROOT);
    }

    @Override
    public V get(Object key) {
        Map.Entry<String, V> e = key instanceof String s ? entries.get(fold(s)) : null;
        return e != null ? e.getValue() : null;
    }

    @Override
    public boolean containsKey(Object key) {
        return key instanceof String s && entries.containsKey(fold(s));
    }

    @Override
    public V put(String key, V value) {
        if (key == null || value == null) {
            throw new NullPointerException();
        }
        Map.Entry<String, V> old = entries.put(fold(key), new SimpleImmutableEntry<>(key, value));
        return old != null ? old.getValue() : null;
    }

    @Override
    public V remove(Object key) {
        Map.Entry<String, V> old = key instanceof String s ? entries.remove(fold(s)) : null;
        return old != null ? old.getValue() : null;
    }

    @Override
    public void clear() {
        entries.clear();
    }

    @Override
    public int size() {
        return entries.size();
    }

    @Override
    public boolean isEmpty() {
        return entries.isEmpty();
    }

    @Override
    public Set<Map.Entry<String, V>> entrySet() {
        return new AbstractSet<>() {
            @Override
            public Iterator<Map.Entry<String, V>> iterator() {
                Iterator<Map.Entry<String, V>> it = entries.values().iterator();
                return new Iterator<>() {
                    private Map.Entry<String, V> last;

                    @Override
                    public boolean hasNext() {
                        return it.hasNext();
                    }

                    @Override
                    public Map.Entry<String, V> next() {
                        Map.Entry<String, V> e = it.next();
                        last = e;

                        return new SimpleEntry<>(e.getKey(), e.getValue()) {
                            @Override
                            public V setValue(V value) {
                                V prev = super.setValue(value);
                                LinkNameMap.this.put(e.getKey(), value);
                                return prev;
                            }
                        };
                    }

                    @Override
                    public void remove() {
                        if (last == null) {
                            throw new IllegalStateException();
                        }
                        entries.remove(fold(last.getKey()), last);
                        last = null;
                    }
                };
            }

            @Override
            public int size() {
                return entries.size();
            }

            @Override
            public void clear() {
                entries.clear();
            }
        };
    }
}

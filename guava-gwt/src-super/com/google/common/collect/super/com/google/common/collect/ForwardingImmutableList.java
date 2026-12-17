/*
 * Copyright (C) 2009 The Guava Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.common.collect;

import static com.google.common.base.Preconditions.checkNotNull;
import static java.util.Collections.emptyList;

import java.util.Collection;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * GWT emulated version of {@link ImmutableList}. TODO(cpovirk): more doc
 *
 * @author Hayward Chan
 */
final class ForwardingImmutableList<E> extends ImmutableList<E> {
  static final ImmutableList<Object> EMPTY = new ForwardingImmutableList<Object>(emptyList());

  private final List<E> delegate;

  /**
   * Wraps {@code delegate} without copying or wrapping in {@code Collections.unmodifiableList}.
   * Callers must ensure {@code delegate} is not mutated after passing it here.
   */
  static <E> ForwardingImmutableList<E> unsafeWrap(List<E> delegate) {
    return new ForwardingImmutableList<E>(delegate);
  }

  private ForwardingImmutableList(List<E> delegate) {
    checkNotNull(delegate);
    this.delegate = delegate;
  }

  @Override
  public int indexOf(@Nullable Object object) {
    return delegate.indexOf(object);
  }

  @Override
  public int lastIndexOf(@Nullable Object object) {
    return delegate.lastIndexOf(object);
  }

  @Override
  public E get(int index) {
    return delegate.get(index);
  }

  @Override
  public ImmutableList<E> subList(int fromIndex, int toIndex) {
    return unsafeDelegateList(delegate.subList(fromIndex, toIndex));
  }

  @Override
  public Object[] toArray() {
    // Note that ArrayList.toArray() doesn't work here because it returns E[]
    // instead of Object[].
    return delegate.toArray(new Object[size()]);
  }

  @Override
  public boolean equals(@Nullable Object obj) {
    return delegate.equals(obj);
  }

  @Override
  public int hashCode() {
    return delegate.hashCode();
  }

  @Override
  public UnmodifiableIterator<E> iterator() {
    return Iterators.unmodifiableIterator(delegate.iterator());
  }

  @Override
  public boolean contains(@Nullable Object object) {
    return object != null && delegate.contains(object);
  }

  @Override
  public boolean containsAll(Collection<?> targets) {
    return delegate.containsAll(targets);
  }

  @Override
  public int size() {
    return delegate.size();
  }

  @Override
  public boolean isEmpty() {
    return delegate.isEmpty();
  }

  @Override
  public <T extends @Nullable Object> T[] toArray(T[] other) {
    return delegate.toArray(other);
  }

  @Override
  public String toString() {
    return delegate.toString();
  }
}

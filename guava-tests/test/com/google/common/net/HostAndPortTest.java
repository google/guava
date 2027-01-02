/*
 * Copyright (C) 2011 The Guava Authors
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

package com.google.common.net;

import static com.google.common.testing.SerializableTester.reserializeAndAssert;
import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertThrows;

import com.google.common.annotations.GwtCompatible;
import com.google.common.annotations.GwtIncompatible;
import com.google.common.annotations.J2ktIncompatible;
import com.google.common.primitives.Bytes;
import com.google.common.primitives.Ints;
import com.google.common.testing.EqualsTester;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InvalidObjectException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.ObjectStreamConstants;
import java.util.Arrays;
import junit.framework.TestCase;
import org.jspecify.annotations.NullUnmarked;
import org.jspecify.annotations.Nullable;

/**
 * Tests for {@link HostAndPort}
 *
 * @author Paul Marks
 */
@GwtCompatible
@NullUnmarked
public class HostAndPortTest extends TestCase {

  public void testFromStringWellFormed() {
    // Well-formed inputs.
    checkFromStringCase("google.com", 80, "google.com", 80, false);
    checkFromStringCase("google.com", 80, "google.com", 80, false);
    checkFromStringCase("192.0.2.1", 82, "192.0.2.1", 82, false);
    checkFromStringCase("[2001::1]", 84, "2001::1", 84, false);
    checkFromStringCase("2001::3", 86, "2001::3", 86, false);
    checkFromStringCase("host:", 80, "host", 80, false);
  }

  public void testFromStringBadDefaultPort() {
    // Well-formed strings with bad default ports.
    checkFromStringCase("gmail.com:81", -1, "gmail.com", 81, true);
    checkFromStringCase("192.0.2.2:83", -1, "192.0.2.2", 83, true);
    checkFromStringCase("[2001::2]:85", -1, "2001::2", 85, true);
    checkFromStringCase("goo.gl:65535", 65536, "goo.gl", 65535, true);
    // No port, bad default.
    checkFromStringCase("google.com", -1, "google.com", -1, false);
    checkFromStringCase("192.0.2.1", 65536, "192.0.2.1", -1, false);
    checkFromStringCase("[2001::1]", -1, "2001::1", -1, false);
    checkFromStringCase("2001::3", 65536, "2001::3", -1, false);
  }

  public void testFromStringUnusedDefaultPort() {
    // Default port, but unused.
    checkFromStringCase("gmail.com:81", 77, "gmail.com", 81, true);
    checkFromStringCase("192.0.2.2:83", 77, "192.0.2.2", 83, true);
    checkFromStringCase("[2001::2]:85", 77, "2001::2", 85, true);
  }

  public void testFromStringNonAsciiDigits() {
    // Same as testFromStringUnusedDefaultPort but with Gujarati digits for port numbers.
    checkFromStringCase("gmail.com:૮1", 77, null, -1, false);
    checkFromStringCase("192.0.2.2:૮૩", 77, null, -1, false);
    checkFromStringCase("[2001::2]:૮૫", 77, null, -1, false);
  }

  public void testFromStringBadPort() {
    // Out-of-range ports.
    checkFromStringCase("google.com:65536", 1, null, 99, false);
    checkFromStringCase("google.com:9999999999", 1, null, 99, false);
    // Invalid port parts.
    checkFromStringCase("google.com:port", 1, null, 99, false);
    checkFromStringCase("google.com:-25", 1, null, 99, false);
    checkFromStringCase("google.com:+25", 1, null, 99, false);
    checkFromStringCase("google.com:25  ", 1, null, 99, false);
    checkFromStringCase("google.com:25\t", 1, null, 99, false);
    checkFromStringCase("google.com:0x25 ", 1, null, 99, false);
  }

  public void testFromStringUnparseableNonsense() {
    // Some nonsense that causes parse failures.
    checkFromStringCase("[goo.gl]", 1, null, 99, false);
    checkFromStringCase("[goo.gl]:80", 1, null, 99, false);
    checkFromStringCase("[", 1, null, 99, false);
    checkFromStringCase("[]:", 1, null, 99, false);
    checkFromStringCase("[]:80", 1, null, 99, false);
    checkFromStringCase("[]bad", 1, null, 99, false);
    checkFromStringCase("[[:]]", 1, null, 99, false);
    checkFromStringCase("[[:]]:108", 1, null, 99, false);
    checkFromStringCase("[2001:db8::a]:25]:443", 1, null, 99, false);
    checkFromStringCase("[::1]:22]", 1, null, 99, false);
  }

  public void testFromStringParseableNonsense() {
    // Examples of nonsense that gets through.
    checkFromStringCase("[[:]", 86, "[:", 86, false);
    checkFromStringCase("x:y:z", 87, "x:y:z", 87, false);
    checkFromStringCase("", 88, "", 88, false);
    checkFromStringCase(":", 99, "", 99, false);
    checkFromStringCase(":123", -1, "", 123, true);
    checkFromStringCase("\nOMG\t", 89, "\nOMG\t", 89, false);
  }

  public void testFromStringParseableIncompleteAddresses() {
    checkFromStringCase("1.2.3", 87, "1.2.3", 87, false);
    checkFromStringCase("1.2.3:99", 87, "1.2.3", 99, true);
    checkFromStringCase("2001:4860:4864:5", 87, "2001:4860:4864:5", 87, false);
    checkFromStringCase("[2001:4860:4864:5]:99", 87, "2001:4860:4864:5", 99, true);
  }

  private static void checkFromStringCase(
      String hpString,
      int defaultPort,
      @Nullable String expectHost,
      int expectPort,
      boolean expectHasExplicitPort) {
    HostAndPort hp;
    try {
      hp = HostAndPort.fromString(hpString);
    } catch (IllegalArgumentException e) {
      // Make sure we expected this.
      assertThat(expectHost).isNull();
      return;
    }
    assertThat(expectHost).isNotNull();

    // Apply withDefaultPort(), yielding hp2.
    boolean badDefaultPort = defaultPort < 0 || defaultPort > 65535;
    HostAndPort hp2 = null;
    if (badDefaultPort) {
      assertThrows(IllegalArgumentException.class, () -> hp.withDefaultPort(defaultPort));
    } else {
      hp2 = hp.withDefaultPort(defaultPort);
    }

    // Check the pre-withDefaultPort() instance.
    if (expectHasExplicitPort) {
      assertTrue(hp.hasPort());
      assertEquals(expectPort, hp.getPort());
    } else {
      assertFalse(hp.hasPort());
      assertThrows(IllegalStateException.class, () -> hp.getPort());
    }
    assertThat(hp.getHost()).isEqualTo(expectHost);

    // Check the post-withDefaultPort() instance (if any).
    if (!badDefaultPort) {
      if (expectPort != -1) {
        assertEquals(expectPort, hp2.getPort());
      } else {
        HostAndPort finalHp2 = hp2;
        assertThrows(IllegalStateException.class, () -> finalHp2.getPort());
      }
      assertThat(hp2.getHost()).isEqualTo(expectHost);
    }
  }

  public void testFromParts() {
    HostAndPort hp = HostAndPort.fromParts("gmail.com", 81);
    assertThat(hp.getHost()).isEqualTo("gmail.com");
    assertTrue(hp.hasPort());
    assertEquals(81, hp.getPort());

    assertThrows(IllegalArgumentException.class, () -> HostAndPort.fromParts("gmail.com:80", 81));

    assertThrows(IllegalArgumentException.class, () -> HostAndPort.fromParts("gmail.com", -1));
  }

  public void testFromHost() {
    HostAndPort hp = HostAndPort.fromHost("gmail.com");
    assertThat(hp.getHost()).isEqualTo("gmail.com");
    assertFalse(hp.hasPort());

    hp = HostAndPort.fromHost("[::1]");
    assertThat(hp.getHost()).isEqualTo("::1");
    assertFalse(hp.hasPort());

    assertThrows(IllegalArgumentException.class, () -> HostAndPort.fromHost("gmail.com:80"));

    assertThrows(IllegalArgumentException.class, () -> HostAndPort.fromHost("[gmail.com]"));

    assertThrows(IllegalArgumentException.class, () -> HostAndPort.fromHost("[::1]:22]"));
  }

  public void testGetPortOrDefault() {
    assertEquals(80, HostAndPort.fromString("host:80").getPortOrDefault(123));
    assertEquals(123, HostAndPort.fromString("host").getPortOrDefault(123));
  }

  public void testHashCodeAndEquals() {
    HostAndPort hpNoPort1 = HostAndPort.fromString("foo::123");
    HostAndPort hpNoPort2 = HostAndPort.fromString("foo::123");
    HostAndPort hpNoPort3 = HostAndPort.fromString("[foo::123]");
    HostAndPort hpNoPort4 = HostAndPort.fromHost("[foo::123]");
    HostAndPort hpNoPort5 = HostAndPort.fromHost("foo::123");

    HostAndPort hpWithPort1 = HostAndPort.fromParts("[foo::123]", 80);
    HostAndPort hpWithPort2 = HostAndPort.fromParts("foo::123", 80);
    HostAndPort hpWithPort3 = HostAndPort.fromString("[foo::123]:80");

    new EqualsTester()
        .addEqualityGroup(hpNoPort1, hpNoPort2, hpNoPort3, hpNoPort4, hpNoPort5)
        .addEqualityGroup(hpWithPort1, hpWithPort2, hpWithPort3)
        .testEquals();
  }

  public void testRequireBracketsForIPv6() {
    // Bracketed IPv6 works fine.
    assertThat(HostAndPort.fromString("[::1]").requireBracketsForIPv6().getHost()).isEqualTo("::1");
    assertThat(HostAndPort.fromString("[::1]:80").requireBracketsForIPv6().getHost())
        .isEqualTo("::1");
    // Non-bracketed non-IPv6 works fine.
    assertThat(HostAndPort.fromString("x").requireBracketsForIPv6().getHost()).isEqualTo("x");
    assertThat(HostAndPort.fromString("x:80").requireBracketsForIPv6().getHost()).isEqualTo("x");

    // Non-bracketed IPv6 fails.
    assertThrows(
        IllegalArgumentException.class,
        () -> HostAndPort.fromString("::1").requireBracketsForIPv6());
  }

  public void testToString() {
    // With ports.
    assertThat(HostAndPort.fromString("foo:101").toString()).isEqualTo("foo:101");
    assertThat(HostAndPort.fromString(":102").toString()).isEqualTo(":102");
    assertThat(HostAndPort.fromParts("1::2", 103).toString()).isEqualTo("[1::2]:103");
    assertThat(HostAndPort.fromString("[::1]:104").toString()).isEqualTo("[::1]:104");

    // Without ports.
    assertThat(HostAndPort.fromString("foo").toString()).isEqualTo("foo");
    assertThat(HostAndPort.fromString("").toString()).isEqualTo("");
    assertThat(HostAndPort.fromString("1::2").toString()).isEqualTo("[1::2]");
    assertThat(HostAndPort.fromString("[::1]").toString()).isEqualTo("[::1]");

    // Garbage in, garbage out.
    assertThat(HostAndPort.fromParts("::]", 107).toString()).isEqualTo("[::]]:107");
    assertThat(HostAndPort.fromString("[[:]:108").toString()).isEqualTo("[[:]:108");
  }

  public void testSerialization() {
    reserializeAndAssert(HostAndPort.fromParts("host", 80));
    reserializeAndAssert(HostAndPort.fromString("host"));
    reserializeAndAssert(HostAndPort.fromString("host:80"));
    reserializeAndAssert(HostAndPort.fromString("[::1]:104"));
    reserializeAndAssert(HostAndPort.fromParts("1::2", 103));
  }

  @J2ktIncompatible
  @GwtIncompatible // ObjectInputStream
  public void testDeserializationRejectsInvalidPort() throws Exception {
    byte[] validBytes = serialize(HostAndPort.fromParts("host", 12345));
    int portOffset = Bytes.indexOf(validBytes, Ints.toByteArray(12345));
    assertThat(portOffset).isAtLeast(0);

    for (int forgedPort : new int[] {-2, 65536, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
      byte[] forged = validBytes.clone();
      System.arraycopy(Ints.toByteArray(forgedPort), 0, forged, portOffset, Ints.BYTES);
      assertDeserializationFails(forged);
    }
  }

  @J2ktIncompatible
  @GwtIncompatible // ObjectInputStream
  public void testDeserializationRejectsNullHost() throws Exception {
    byte[] validBytes = serialize(HostAndPort.fromParts("host", 12345));
    int portOffset = Bytes.indexOf(validBytes, Ints.toByteArray(12345));
    assertThat(portOffset).isAtLeast(0);

    // `host` is serialized immediately after the 4-byte `port` field.
    byte[] forged = Arrays.copyOf(validBytes, portOffset + Ints.BYTES + 1);
    forged[portOffset + Ints.BYTES] = ObjectStreamConstants.TC_NULL;
    assertDeserializationFails(forged);
  }

  @J2ktIncompatible
  @GwtIncompatible // ObjectOutputStream
  private static byte[] serialize(HostAndPort object) throws IOException {
    ByteArrayOutputStream baos = new ByteArrayOutputStream();
    try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
      oos.writeObject(object);
    }
    return baos.toByteArray();
  }

  @J2ktIncompatible
  @GwtIncompatible // ObjectInputStream
  private static void assertDeserializationFails(byte[] bytes) throws IOException {
    try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
      assertThrows(InvalidObjectException.class, ois::readObject);
    }
  }
}

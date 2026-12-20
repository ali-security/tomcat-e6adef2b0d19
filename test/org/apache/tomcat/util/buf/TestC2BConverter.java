/*
 *  Licensed to the Apache Software Foundation (ASF) under one or more
 *  contributor license agreements.  See the NOTICE file distributed with
 *  this work for additional information regarding copyright ownership.
 *  The ASF licenses this file to You under the Apache License, Version 2.0
 *  (the "License"); you may not use this file except in compliance with
 *  the License.  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package org.apache.tomcat.util.buf;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CoderResult;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.Assert;
import org.junit.Test;

public class TestC2BConverter {

    @Test
    public void testRecycleWithEncoderResetFailure() throws Exception {
        // A failure to reset the encoder must not prevent the remainder of the
        // converter (e.g. any leftover characters) from being recycled else
        // data may leak from one response to the next.
        C2BConverter conv = new C2BConverter(new EncoderResetFailureCharset());

        CharChunk cc = new CharChunk(32);
        ByteChunk bc = new ByteChunk(32);

        // High surrogate without the low surrogate leaves a leftover character
        cc.append('\uD83D');
        conv.convert(cc, bc);
        Assert.assertEquals(0, bc.getLength());
        Assert.assertTrue(conv.isUndeflow());

        cc.recycle();
        bc.recycle();
        conv.recycle();

        // The leftover character from the previous use must have been discarded
        Assert.assertFalse(conv.isUndeflow());

        cc.append("ABC");
        conv.convert(cc, bc);
        Assert.assertArrayEquals("ABC".getBytes(StandardCharsets.US_ASCII),
                Arrays.copyOfRange(bc.getBuffer(), bc.getStart(), bc.getEnd()));
    }


    private static class EncoderResetFailureCharset extends Charset {

        EncoderResetFailureCharset() {
            super("X-Tomcat-Test-Encoder-Reset-Failure", null);
        }

        @Override
        public boolean contains(Charset cs) {
            return StandardCharsets.UTF_8.contains(cs);
        }

        @Override
        public CharsetDecoder newDecoder() {
            return StandardCharsets.UTF_8.newDecoder();
        }

        @Override
        public CharsetEncoder newEncoder() {
            return new EncoderResetFailureEncoder(this);
        }
    }


    private static class EncoderResetFailureEncoder extends CharsetEncoder {

        private final CharsetEncoder delegate = StandardCharsets.UTF_8.newEncoder();

        EncoderResetFailureEncoder(Charset cs) {
            super(cs, 1.1f, 3.0f);
        }

        @Override
        protected CoderResult encodeLoop(CharBuffer in, ByteBuffer out) {
            return delegate.encode(in, out, false);
        }

        @Override
        protected void implReset() {
            throw new IllegalStateException("Simulated encoder reset failure");
        }
    }
}

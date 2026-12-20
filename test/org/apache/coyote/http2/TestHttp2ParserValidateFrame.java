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
package org.apache.coyote.http2;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

import org.junit.Assert;
import org.junit.Test;

/*
 * When the initial SETTINGS frame is expected, an invalid frame that is also of the wrong type must trigger a
 * connection error rather than a stream error so the connection is closed instead of being left waiting.
 */
public class TestHttp2ParserValidateFrame {

    private static final int MAX_FRAME_SIZE = 16384;


    @Test
    public void testOversizedFrameWhenSettingsExpected() throws Exception {
        doTestConnectionException(FrameType.DATA, 1, MAX_FRAME_SIZE + 1);
    }


    @Test
    public void testOversizedHeadersFrameWhenSettingsExpected() throws Exception {
        doTestConnectionException(FrameType.HEADERS, 1, Integer.MAX_VALUE >> 8);
    }


    @Test
    public void testPingWrongStreamWhenSettingsExpected() throws Exception {
        doTestConnectionException(FrameType.PING, 1, 8);
    }


    @Test
    public void testPingWrongSizeWhenSettingsExpected() throws Exception {
        doTestConnectionException(FrameType.PING, 0, 7);
    }


    @Test
    public void testValidFrameOfWrongTypeWhenSettingsExpected() throws Exception {
        Http2Parser parser = createParser();
        try {
            parser.validateFrame(FrameType.SETTINGS, FrameType.WINDOW_UPDATE, 1, 0, 4);
            Assert.fail("No exception thrown");
        } catch (StreamException se) {
            // Expected
        }
    }


    @Test
    public void testValidSettingsFrame() throws Exception {
        Http2Parser parser = createParser();
        parser.validateFrame(FrameType.SETTINGS, FrameType.SETTINGS, 0, 0, 6);
    }


    private void doTestConnectionException(FrameType frameType, int streamId, int payloadSize) throws Exception {
        Http2Parser parser = createParser();
        try {
            parser.validateFrame(FrameType.SETTINGS, frameType, streamId, 0, payloadSize);
            Assert.fail("No exception thrown");
        } catch (Http2Exception e) {
            Assert.assertTrue(e.getClass().getName() + ": " + e.getMessage(), e instanceof ConnectionException);
        }
    }


    private static Http2Parser createParser() {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("getMaxFrameSize".equals(method.getName())) {
                return Integer.valueOf(MAX_FRAME_SIZE);
            }
            Class<?> returnType = method.getReturnType();
            if (returnType == boolean.class) {
                return Boolean.FALSE;
            } else if (returnType == int.class) {
                return Integer.valueOf(0);
            } else if (returnType == long.class) {
                return Long.valueOf(0);
            }
            return null;
        };
        Http2Parser.Input input = (Http2Parser.Input) Proxy.newProxyInstance(
                TestHttp2ParserValidateFrame.class.getClassLoader(), new Class<?>[] { Http2Parser.Input.class },
                handler);
        Http2Parser.Output output = (Http2Parser.Output) Proxy.newProxyInstance(
                TestHttp2ParserValidateFrame.class.getClassLoader(), new Class<?>[] { Http2Parser.Output.class },
                handler);
        return new Http2Parser("test", input, output);
    }
}

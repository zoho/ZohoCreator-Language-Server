package com.zoho.deluge.extension;

import java.io.IOException;
import java.io.OutputStream;

public class PerThreadBufferedOutputStream extends OutputStream {

    private final OutputStream delegate;

    private final ThreadLocal<byte[]> threadBuf = ThreadLocal.withInitial(() -> new byte[8192]);
    private final ThreadLocal<Integer> threadBufLen = ThreadLocal.withInitial(() -> 0);

    public PerThreadBufferedOutputStream(OutputStream delegate) {
        this.delegate = delegate;
    }

    @Override
    public void write(int b) {
        ensureCapacity(1);
        byte[] buf = threadBuf.get();
        int len = threadBufLen.get();
        buf[len] = (byte) b;
        threadBufLen.set(len + 1);
    }

    @Override
    public void write(byte[] b, int off, int len) {
        ensureCapacity(len);
        byte[] buf = threadBuf.get();
        int bufLen = threadBufLen.get();
        System.arraycopy(b, off, buf, bufLen, len);
        threadBufLen.set(bufLen + len);
    }

    @Override
    public synchronized void flush() throws IOException {
        byte[] buf = threadBuf.get();
        int len = threadBufLen.get();
        if (len > 0) {
            delegate.write(buf, 0, len);
            delegate.flush();
            threadBufLen.set(0);
        }
    }

    @Override
    public void close() throws IOException {
        delegate.close();
    }

    private void ensureCapacity(int needed) {
        byte[] buf = threadBuf.get();
        int len = threadBufLen.get();
        if (len + needed > buf.length) {
            int newSize = Math.max(buf.length * 2, len + needed);
            byte[] grown = new byte[newSize];
            System.arraycopy(buf, 0, grown, 0, len);
            threadBuf.set(grown);
        }
    }
}

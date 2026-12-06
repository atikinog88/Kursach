package ru.sut.udptest.net;

import ru.sut.udptest.protocol.TestPacket;

@FunctionalInterface
public interface PacketListener {
    void onPacket(TestPacket packet, int sizeBytes, long recvTimeUs);
}
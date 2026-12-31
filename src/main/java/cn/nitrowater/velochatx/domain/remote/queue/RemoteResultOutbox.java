package cn.nitrowater.velochatx.domain.remote.queue;

import cn.nitrowater.velochatx.domain.remote.protocol.RemoteDto;

import java.util.List;

/**
 * Durable outbox contract for command results (H2 in production, in-memory in tests).
 */
public interface RemoteResultOutbox {

    void enqueue(String commandId, RemoteDto.CommandResultReq result);

    List<QueuedResult> drain();

    void delete(long id);

    int count();

    void trim(int limit);

    record QueuedResult(long id, String commandId, RemoteDto.CommandResultReq result) {
    }
}

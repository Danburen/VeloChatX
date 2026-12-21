package cn.nitrowater.velochatx.domain.remote.queue;

import java.util.List;
import cn.nitrowater.velochatx.domain.remote.RemoteDto;

/** Durable outbox contract for command results (H2 in production, in-memory in tests). */
public interface RemoteResultOutbox {

    void enqueue(RemoteDto.CommandResultReq result);

    List<QueuedResult> drain();

    void delete(long id);

    int count();

    void trim(int limit);

    record QueuedResult(long id, RemoteDto.CommandResultReq result) {
    }
}

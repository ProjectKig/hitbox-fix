package com.playkig.hitboxfix;

import java.util.UUID;

public interface FakeEntityConsumer {
  void accept(int fakeEntityId, UUID fakeUuid, FakePlayerTemplate template);
}

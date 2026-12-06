package dev.recipeapp.cleanup;

import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AccountCleanupHandlerTest {
    @Test
    void doesNotAcknowledgeDeletionBeforeCleanupIsImplemented() {
        var message = new SQSEvent.SQSMessage();
        message.setMessageId("pending-deletion");
        message.setBody("{\"userId\":\"test-user\"}");
        var event = new SQSEvent();
        event.setRecords(List.of(message));
        assertThrows(UnsupportedOperationException.class,
            () -> new AccountCleanupHandler().handleRequest(event, null));
    }
}

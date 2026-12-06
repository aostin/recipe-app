package dev.recipeapp.cleanup;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;

/** Packaging scaffold: fail to avoid acknowledging unprocessed account deletions. */
public class AccountCleanupHandler implements RequestHandler<SQSEvent, Void> {
    @Override
    public Void handleRequest(SQSEvent event, Context context) {
        throw new UnsupportedOperationException("Account cleanup is not implemented yet");
    }
}

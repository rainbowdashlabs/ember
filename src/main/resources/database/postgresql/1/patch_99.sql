-- The message stream stays open as long as a tab does, so its recorded durations are no response times. They are
-- removed from the request statistics, which no longer record the stream.

DELETE FROM ember_schema.api_request_log WHERE path LIKE '%/messages/events';

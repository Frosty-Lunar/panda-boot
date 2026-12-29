-- API log payloads created before this migration may contain credentials in headers, query strings or JSON bodies.
-- Keep operational metadata only; new logs are captured through the mandatory sanitization policy.
UPDATE system_api_log
SET request_url = SUBSTRING_INDEX(request_url, '?', 1),
    request_params = NULL,
    request_body = NULL,
    request_headers = NULL,
    response_body = NULL,
    response_headers = NULL,
    error_message = CASE WHEN success = 0 THEN '请求处理失败' ELSE NULL END;

ALTER TABLE system_api_log
    DROP COLUMN exception_detail;

-- Runs after 01_schema.sql (SnailJob vsj2.0.0 DDL, fetched by run.sh).
-- Seeds the namespace group SnailJobLiveIT registers under, plus one fixed-interval
-- job routed to the StackRivet dispatch executor / it-echo handler.
USE snail_job;

-- Registration group (namespace + token match SnailJobLiveIT's snail-job.* props).
INSERT INTO sj_group_config
  (namespace_id, group_name, description, token, group_status, version, group_partition, id_generator_mode, init_scene, create_dt, update_dt)
VALUES
  ('764d604ec6fc45f68cd92514c40e9e1a', 'stackrivet_test_group', 'StackRivet e2e',
   'snailjob-local-test-token', 1, 1, 0, 1, 1, now(), now())
ON DUPLICATE KEY UPDATE group_status = 1, token = VALUES(token);

-- Fixed-interval job (every 10s; next_trigger_at = now so it is due immediately).
-- executor_info = the single SnailJob executor; args_str.handler routes inside StackRivet.
INSERT INTO sj_job
  (id, namespace_id, biz_id, group_name, job_name, args_str, args_type, next_trigger_at, job_status,
   task_type, route_key, executor_type, executor_info, trigger_type, trigger_interval, block_strategy,
   bucket_index, resident, description, deleted)
VALUES
  (920260602001, '764d604ec6fc45f68cd92514c40e9e1a', 'stackrivet-it-echo', 'stackrivet_test_group',
   'StackRivet IT echo', '{"handler":"it-echo","msg":"live"}', 1, UNIX_TIMESTAMP() * 1000, 1,
   1, 4, 1, 'stackRivetDispatchExecutor', 2, '10', 1,
   1, 0, 'StackRivet e2e', 0)
ON DUPLICATE KEY UPDATE job_status = 1, executor_info = 'stackRivetDispatchExecutor';

-- Failing job: routes to the it-fail handler (returns failure) with retry enabled, so the e2e can
-- assert the failure path is dispatched through the adapter (and SnailJob retries it).
INSERT INTO sj_job
  (id, namespace_id, biz_id, group_name, job_name, args_str, args_type, next_trigger_at, job_status,
   task_type, route_key, executor_type, executor_info, trigger_type, trigger_interval, block_strategy,
   max_retry_times, retry_interval, bucket_index, resident, description, deleted)
VALUES
  (920260602002, '764d604ec6fc45f68cd92514c40e9e1a', 'stackrivet-it-fail', 'stackrivet_test_group',
   'StackRivet IT fail', '{"handler":"it-fail"}', 1, UNIX_TIMESTAMP() * 1000, 1,
   1, 4, 1, 'stackRivetDispatchExecutor', 2, '10', 1,
   2, '1', 1, 0, 'StackRivet e2e (failure+retry)', 0)
ON DUPLICATE KEY UPDATE job_status = 1, executor_info = 'stackRivetDispatchExecutor';

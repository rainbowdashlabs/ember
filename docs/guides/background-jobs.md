# Background jobs

How periodic and deferred work runs: who owns it, how it is scheduled, what happens at shutdown, and how to test it without waiting. Paths are relative to `src/main/java/dev/chojo/ember` unless they start with `src/`.

## What it is

- **One scheduler.** `lifecycle/TaskScheduler` is the only place background work runs. One platform thread keeps time and hands every run to a virtual thread of its own, so a blocking run holds nothing but itself. Every run is guarded: an exception is logged under the work's name and the schedule carries on.
- **A class declares its tasks; it never starts them.** A `lifecycle/TaskSource` returns its `lifecycle/ScheduledTask`s: a name (lower case words with hyphens, unique on the instance), a `lifecycle/Schedule` and the work. `Schedule.fixedDelay` starts the next run one period after the previous one finished, `fixedRate` starts runs one period apart and skips a run while the previous one is busy, `once` runs one time after a delay. A task never overlaps itself.
- **Other kinds of work** go through the same scheduler:
  - `later(name, delay, work)`: once, after a delay;
  - `background(name, work)`: now, on a virtual thread, fire and forget;
  - `lane(name)` / `lane(name, capacity)`: a `lifecycle/SerialLane`, a queue that runs one item at a time in order, without holding a thread while empty;
  - `executor()`: the virtual thread executor for work that handles its own results, such as a fan-out waiting on its futures.
- **Shutdown.** `lifecycle/Lifecycle` stops the HTTP server, then the scheduler (`stop(grace)`: nothing new starts, running work gets the grace period, then is interrupted), then calls every `lifecycle/ShutdownFlush` in its `order()`, so buffered counters reach the database before the pool closes. Example: `feature/traffic/service/StationTrafficRecorder`.
- **Visible to the administrator.** `GET /admin/tasks` (`feature/system/route/TaskStatusRoutes`) lists every task with its last runs and outcome.
- **The rule.** `src/test/java/dev/chojo/ember/architecture/ArchitectureTest.threadsAreLeftToTheScheduler` fails for any class outside `lifecycle` that creates a thread, an executor or a shutdown hook.

## Checklist: a periodic job

1. Let the service that owns the work implement `TaskSource` and return its tasks. Example: `feature/federationgroup/service/GroupHousekeeping.scheduledTasks` returns `new ScheduledTask("federation-group-housekeeping", Schedule.fixedDelay(Duration.ofMinutes(10), Duration.ofHours(6)), () -> sweep(Instant.now()))`.
2. Give the work method the moment it counts from as a parameter (`sweep(Instant now)`), or inject a `Clock`, so a test can choose the time.
3. Bind the class in the `Multibinder<TaskSource>` in `EmberModule`.
4. Keep one run short and idempotent: it may be skipped, run late, or stop halfway at shutdown, and the next run has to put things right.
5. Buffers that must survive a shutdown implement `ShutdownFlush` and are bound in the `Multibinder<ShutdownFlush>`.
6. Test the work method directly with a fixed moment, or with `src/test/java/dev/chojo/ember/MovableClock` (`advance(duration)`) where the code reads a clock. No test waits for the scheduler.

## Traps

- **A thread of your own** fails the architecture test, and would also escape the shutdown order and the guarded logging. Use `background` or a lane.
- **`Instant.now()` inside the logic** makes the job untestable without sleeping. Read the time once at the edge and pass it in.
- **`fixedRate` skips, it does not queue.** A run that takes longer than its period loses the next one.
- **Work started from a request** with `background` outlives the request but not a shutdown; whatever must not be lost belongs in the database first.

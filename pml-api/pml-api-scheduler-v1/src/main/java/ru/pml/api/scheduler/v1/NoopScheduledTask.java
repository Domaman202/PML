package ru.pml.api.scheduler.v1;

final class NoopScheduledTask implements ScheduledTask {

    static final NoopScheduledTask INSTANCE = new NoopScheduledTask();

    private NoopScheduledTask() {
    }

    @Override
    public void cancel() {
        // no-op
    }

    @Override
    public boolean isCancelled() {
        // Treated as cancelled/inactive: nothing was scheduled.
        return true;
    }

    @Override
    public String toString() {
        return "ScheduledTask{NOOP}";
    }
}

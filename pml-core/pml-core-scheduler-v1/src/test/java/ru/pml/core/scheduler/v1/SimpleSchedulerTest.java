package ru.pml.core.scheduler.v1;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import ru.pml.api.scheduler.v1.ScheduledTask;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class SimpleSchedulerTest {

    private SimpleScheduler scheduler;

    @AfterEach
    void tearDown() {
        if (scheduler != null) {
            scheduler.shutdown();
            scheduler = null;
        }
    }

    @Test
    void submitGlobalCancelBeforeRun() throws Exception {
        scheduler = new SimpleScheduler(10L);

        final CountDownLatch blockerStarted = new CountDownLatch(1);
        final CountDownLatch releaseBlocker = new CountDownLatch(1);
        scheduler.runGlobal(new Runnable() {
            @Override
            public void run() {
                blockerStarted.countDown();
                await(releaseBlocker);
            }
        });

        assertTrue(blockerStarted.await(2, TimeUnit.SECONDS), "blocker should start");

        final AtomicBoolean ran = new AtomicBoolean(false);
        ScheduledTask task = scheduler.submitGlobal(new Runnable() {
            @Override
            public void run() {
                ran.set(true);
            }
        });

        assertNotNull(task);
        assertFalse(task.isCancelled());
        assertTrue(task.isActive());

        task.cancel();
        assertTrue(task.isCancelled());
        assertFalse(task.isActive());

        releaseBlocker.countDown();

        // Drain global queue to make sure the cancelled wrapper was processed.
        final CountDownLatch drained = new CountDownLatch(1);
        scheduler.runGlobal(new Runnable() {
            @Override
            public void run() {
                drained.countDown();
            }
        });
        assertTrue(drained.await(2, TimeUnit.SECONDS), "global queue should drain");

        assertFalse(ran.get(), "cancelled submitted global task must not run");
    }

    @Test
    void submitAsyncCancelBeforeRun() throws Exception {
        scheduler = new SimpleScheduler(10L);

        // SimpleScheduler uses a 2-thread async pool; occupy both threads.
        final CountDownLatch blockersStarted = new CountDownLatch(2);
        final CountDownLatch releaseBlockers = new CountDownLatch(1);
        Runnable blocker = new Runnable() {
            @Override
            public void run() {
                blockersStarted.countDown();
                await(releaseBlockers);
            }
        };
        scheduler.runAsync(blocker);
        scheduler.runAsync(blocker);

        assertTrue(blockersStarted.await(2, TimeUnit.SECONDS), "async blockers should start");

        final AtomicBoolean ran = new AtomicBoolean(false);
        ScheduledTask task = scheduler.submitAsync(new Runnable() {
            @Override
            public void run() {
                ran.set(true);
            }
        });

        assertNotNull(task);
        assertTrue(task.isActive());
        task.cancel();
        assertTrue(task.isCancelled());
        assertFalse(task.isActive());

        releaseBlockers.countDown();

        // Wait a bit for async queue to process the cancelled wrapper.
        Thread.sleep(150L);
        assertFalse(ran.get(), "cancelled submitted async task must not run");
    }

    @Test
    void aliasesWork() throws Exception {
        scheduler = new SimpleScheduler(10L);

        // isGlobalThread alias
        final AtomicReference<Boolean> globalSeen = new AtomicReference<Boolean>(null);
        final AtomicReference<Boolean> aliasSeen = new AtomicReference<Boolean>(null);
        final CountDownLatch threadCheck = new CountDownLatch(1);
        scheduler.runGlobal(new Runnable() {
            @Override
            public void run() {
                globalSeen.set(scheduler.isGlobalThread());
                aliasSeen.set(scheduler.isMainThread());
                threadCheck.countDown();
            }
        });
        assertTrue(threadCheck.await(2, TimeUnit.SECONDS));
        assertEquals(Boolean.TRUE, globalSeen.get());
        assertEquals(aliasSeen.get(), globalSeen.get());

        // runLater alias
        final CountDownLatch laterRan = new CountDownLatch(1);
        ScheduledTask later = scheduler.runLater(1L, new Runnable() {
            @Override
            public void run() {
                laterRan.countDown();
            }
        });
        assertNotNull(later);
        assertTrue(laterRan.await(2, TimeUnit.SECONDS), "runLater task should run");

        // runRepeating alias
        final CountDownLatch repeated = new CountDownLatch(3);
        final AtomicInteger count = new AtomicInteger(0);
        ScheduledTask repeating = scheduler.runRepeating(0L, 1L, new Runnable() {
            @Override
            public void run() {
                count.incrementAndGet();
                repeated.countDown();
            }
        });
        assertNotNull(repeating);
        assertTrue(repeated.await(2, TimeUnit.SECONDS), "runRepeating task should run repeatedly");
        repeating.cancel();
        assertTrue(repeating.isCancelled());
        assertFalse(repeating.isActive());
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(e);
        }
    }
}

package com.dylibso.chicory.runtime;

import static com.dylibso.chicory.runtime.PortableRuntimeTest.check;
import static com.dylibso.chicory.runtime.PortableRuntimeTest.fixture;

import com.dylibso.chicory.wasm.types.OpCode;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

final class ConditionalBranchInterruptionTest {
    static void verify() throws Exception {
        assertInterrupted("branchIf", OpCode.BR_IF);
        for (long index : new long[] {0, 1, -1}) {
            assertInterrupted("branchTable", OpCode.BR_TABLE, index);
        }
        System.out.println(
                "PASS: conditional-only and table-only loops observe interruption and preserve"
                        + " instance reuse");
    }

    private static void assertInterrupted(String name, OpCode opcode, long... args)
            throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch returned = new CountDownLatch(1);
        AtomicBoolean cleanup = new AtomicBoolean();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        RuntimeException cleanupOnly = new RuntimeException("Interrupted test cleanup");
        Instance instance =
                Instance.builder(fixture("branch-interruption"))
                        .withUnsafeExecutionListener(
                                (instruction, stack) -> {
                                    if (cleanup.get()) throw cleanupOnly;
                                    if (instruction.opcode() == opcode) entered.countDown();
                                })
                        .build();
        Thread worker =
                new Thread(
                        () -> {
                            try {
                                instance.export(name).apply(args);
                            } catch (Throwable error) {
                                failure.set(error);
                            } finally {
                                returned.countDown();
                            }
                        },
                        "chicory-branch-interruption-test");
        worker.start();
        try {
            check(entered.await(5, TimeUnit.SECONDS), "loop must reach its actual backedge");
            worker.interrupt();
            check(returned.await(2, TimeUnit.SECONDS), "backedge must observe thread interruption");
            check(
                    failure.get() instanceof ChicoryInterruptedException,
                    "original interruption type must be preserved");
            check(instance.export("value").apply()[0] == 42, "instance reuse after interruption");
        } finally {
            cleanup.set(true);
            worker.interrupt();
            worker.join(5000);
            check(!worker.isAlive(), "owned test worker must stop");
        }
    }
}

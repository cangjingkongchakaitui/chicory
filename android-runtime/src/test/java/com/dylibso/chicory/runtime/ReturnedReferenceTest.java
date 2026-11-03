package com.dylibso.chicory.runtime;

import static com.dylibso.chicory.runtime.PortableRuntimeTest.check;
import static com.dylibso.chicory.runtime.PortableRuntimeTest.fixture;

import com.dylibso.chicory.runtime.internal.GcRefStore;
import com.dylibso.chicory.wasm.types.FunctionType;
import com.dylibso.chicory.wasm.types.ValType;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

final class ReturnedReferenceTest {
    static void verify() throws Exception {
        for (String name : List.of("Struct", "Extern", "Exception")) {
            verify(name, "number");
            verify(name, "external");
        }
        System.out.println(
                "PASS: returned struct, externref and exnref survive collection without retaining"
                        + " numeric or unmanaged external results");
    }

    private static void verify(String name, String result) throws Exception {
        GcRefStore heap = new GcRefStore();
        AtomicReference<WeakReference<WasmGcRef>> returned = new AtomicReference<>();
        WasmFunctionHandle capture =
                (owner, values) -> {
                    WasmGcRef value = heap.get((int) values[0]);
                    check(value != null, "live callback reference");
                    returned.set(new WeakReference<>(value));
                    return new long[0];
                };
        Instance instance =
                Instance.builder(fixture("returned-reference"))
                        .withGcRefStore(heap)
                        .withImportValues(
                                ImportValues.builder()
                                        .addFunction(
                                                new ImportFunction(
                                                        "host",
                                                        "object",
                                                        FunctionType.of(
                                                                List.of(ValType.ExternRef),
                                                                List.of()),
                                                        capture))
                                        .addFunction(
                                                new ImportFunction(
                                                        "host",
                                                        "exception",
                                                        FunctionType.of(
                                                                List.of(ValType.ExnRef), List.of()),
                                                        capture))
                                        .build())
                        .build();
        WeakReference<WasmGcRef> garbage = allocateGarbage(heap, instance);
        int address = (int) instance.export("make" + name).apply()[0];
        awaitCollection(garbage);
        assertReturned(heap, instance, name, address, returned.get());
        allocateGarbage(heap, instance);
        long plain = result.equals("number") ? address : Integer.toUnsignedLong(address);
        check(instance.export(result).apply(plain)[0] == plain, "plain address result");
        awaitCollection(returned.get());
    }

    private static WeakReference<WasmGcRef> allocateGarbage(GcRefStore heap, Instance instance) {
        WasmGcRef value = new WasmI31Ref(7);
        WeakReference<WasmGcRef> reference = new WeakReference<>(value);
        heap.put(instance, value);
        for (int i = 0; i < 8192; i++) heap.put(instance, new WasmI31Ref(i));
        return reference;
    }

    private static void assertReturned(
            GcRefStore heap,
            Instance instance,
            String name,
            int address,
            WeakReference<WasmGcRef> value) {
        check(value != null && value.get() != null, "returned " + name + " must remain alive");
        try (var retained = heap.retain(address)) {
            check(
                    instance.export("read" + name).apply(retained.address())[0] == 42,
                    "returned " + name + " remains usable");
        }
    }

    private static void awaitCollection(WeakReference<?> reference) throws InterruptedException {
        long deadline = System.nanoTime() + 5_000_000_000L;
        while (reference.get() != null && System.nanoTime() < deadline) {
            System.gc();
            Thread.sleep(15);
        }
        check(reference.get() == null, "unretained object must be collected");
    }
}

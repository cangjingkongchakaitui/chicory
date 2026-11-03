package com.dylibso.chicory.runtime;

import com.dylibso.chicory.runtime.internal.GcRefStore;
import com.dylibso.chicory.wasm.Parser;
import com.dylibso.chicory.wasm.WasmModule;
import com.dylibso.chicory.wasm.types.FunctionType;
import com.dylibso.chicory.wasm.types.ValType;

import java.util.List;

public final class PortableRuntimeTest {
    static WasmModule fixture(String name) throws Exception {
        try (var stream =
                PortableRuntimeTest.class.getResourceAsStream("/wasm/" + name + ".wasm")) {
            if (stream == null) throw new AssertionError("Missing fixture " + name);
            return Parser.parse(stream.readAllBytes());
        }
    }

    public static void main(String[] args) throws Exception {
        ReturnedReferenceTest.verify();
        ElementFunctionDeclarationTest.verify();
        ConditionalBranchInterruptionTest.verify();
        var tail = Instance.builder(fixture("tail")).build();
        check(tail.export("run").apply(100000)[0] == 42, "tail locals reset");
        var memory = Instance.builder(fixture("memory")).build();
        check(
                memory.export("read").apply()[0] == 42 && memory.memory(0) != memory.memory(1),
                "multiple memories");
        Instance.builder(fixture("fence")).build().export("run").apply();
        var i31 = Instance.builder(fixture("gc-i31-extern")).build();
        check(
                i31.export("run").apply()[0] == 42 && i31.export("equal").apply()[0] == 1,
                "boxed extern i31");
        var bounds = Instance.builder(fixture("gc-bounds")).build();
        for (String name : List.of("fill", "copy", "init", "new")) {
            try {
                bounds.export(name).apply();
                throw new AssertionError("Missing unsigned bounds trap " + name);
            } catch (TrapException expected) {
            }
        }
        var heap = new GcRefStore();
        var functions = new FunctionReferenceStore();
        var source =
                Instance.builder(fixture("eh-source"))
                        .withGcRefStore(heap)
                        .withFunctionReferenceStore(functions)
                        .build();
        var caller =
                Instance.builder(fixture("eh-caller"))
                        .withGcRefStore(heap)
                        .withFunctionReferenceStore(functions)
                        .withImportValues(
                                ImportValues.builder()
                                        .addTag(new ImportTag("host", "tag", source.tag(0)))
                                        .addTable(new ImportTable("host", "table", source.table(0)))
                                        .addFunction(
                                                new ImportFunction(
                                                        "host",
                                                        "fail",
                                                        source.type(source.functionType(0)),
                                                        (owner, values) ->
                                                                source.getMachine().call(0, values),
                                                        source,
                                                        0))
                                        .build())
                        .build();
        for (String name : List.of("direct", "indirect", "byref"))
            check(
                    caller.export(name)
                                    .apply(
                                            name.equals("byref")
                                                    ? new long[] {functions.register(source, 0)}
                                                    : new long[0])[0]
                            == 42,
                    "cross-module EH " + name);
        for (String inner : List.of("inner", "innerTail", "innerTailIndirect", "innerTailRef")) {
            var module = fixture("eh-reentry-tail");
            var instance =
                    Instance.builder(module)
                            .withImportValues(
                                    ImportValues.builder()
                                            .addFunction(
                                                    new ImportFunction(
                                                            "host",
                                                            "callback",
                                                            FunctionType.of(
                                                                    List.of(),
                                                                    List.of(ValType.I32)),
                                                            (owner, values) -> {
                                                                try {
                                                                    owner.export(inner).apply();
                                                                    throw new AssertionError(
                                                                            "Inner exception"
                                                                                + " crossed host"
                                                                                + " entry");
                                                                } catch (WasmException expected) {
                                                                    return new long[] {7};
                                                                }
                                                            }))
                                            .build())
                            .build();
            check(instance.export("outer").apply()[0] == 7, "reentrant EH " + inner);
        }
        System.out.println(
                "PASS: portable tail calls, memories, GC bounds, i31, cross-module and reentrant"
                        + " exception boundaries");
    }

    static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}

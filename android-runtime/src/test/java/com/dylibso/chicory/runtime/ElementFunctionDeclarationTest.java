package com.dylibso.chicory.runtime;

import static com.dylibso.chicory.runtime.PortableRuntimeTest.check;

import com.dylibso.chicory.wasm.InvalidException;
import com.dylibso.chicory.wasm.Parser;

import java.io.ByteArrayOutputStream;

final class ElementFunctionDeclarationTest {
    static void verify() {
        for (int mode = 0; mode < 8; mode++) {
            Instance instance = Instance.builder(Parser.parse(module(mode, 0, 0))).build();
            int address = (int) instance.getMachine().call(0, new long[0])[0];
            FunctionReference function = instance.functionReference(address);
            check(
                    function.instance() == instance && function.index() == 0,
                    "declared function owner");
            expectInvalid(module(mode, 0, 1));
            expectInvalid(module(mode, 1, 0));
        }
        expectInvalid(module(-1, 0, 0));
        System.out.println(
                "PASS: all eight element encodings declare functions while missing and invalid"
                        + " references remain rejected");
    }

    private static void expectInvalid(byte[] binary) {
        boolean rejected = false;
        try {
            Parser.parse(binary);
        } catch (InvalidException expected) {
            rejected = true;
        }
        check(rejected, "invalid function reference must be rejected");
    }

    private static byte[] module(int mode, int element, int reference) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] header = {0, 0x61, 0x73, 0x6d, 1, 0, 0, 0};
        bytes.write(header, 0, header.length);
        section(bytes, 1, 1, 0x60, 0, 1, 0x70);
        section(bytes, 3, 1, 0);
        if (mode >= 0 && (mode & 1) == 0) {
            section(bytes, 4, 1, 0x70, 0, 1);
        }
        switch (mode) {
            case 0 -> section(bytes, 9, 1, mode, 0x41, 0, 0x0b, 1, element);
            case 1, 3 -> section(bytes, 9, 1, mode, 0, 1, element);
            case 2 -> section(bytes, 9, 1, mode, 0, 0x41, 0, 0x0b, 0, 1, element);
            case 4 -> section(bytes, 9, 1, mode, 0x41, 0, 0x0b, 1, 0xd2, element, 0x0b);
            case 5, 7 -> section(bytes, 9, 1, mode, 0x70, 1, 0xd2, element, 0x0b);
            case 6 -> section(bytes, 9, 1, mode, 0, 0x41, 0, 0x0b, 0x70, 1, 0xd2, element, 0x0b);
            case -1 -> {}
            default -> throw new IllegalArgumentException("Unknown element encoding " + mode);
        }
        section(bytes, 10, 1, 4, 0, 0xd2, reference, 0x0b);
        return bytes.toByteArray();
    }

    private static void section(ByteArrayOutputStream bytes, int id, int... body) {
        bytes.write(id);
        bytes.write(body.length);
        for (int value : body) bytes.write(value);
    }
}

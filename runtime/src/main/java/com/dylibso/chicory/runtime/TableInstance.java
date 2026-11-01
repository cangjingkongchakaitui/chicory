package com.dylibso.chicory.runtime;

import static com.dylibso.chicory.wasm.types.Value.REF_NULL_VALUE;

import com.dylibso.chicory.wasm.ChicoryException;
import com.dylibso.chicory.wasm.UninstantiableException;
import com.dylibso.chicory.wasm.types.Table;
import com.dylibso.chicory.wasm.types.TableLimits;
import com.dylibso.chicory.wasm.types.ValType;

import java.util.Arrays;

public class TableInstance {

    private final Table table;
    private Instance[] instances;
    private int[] refs;

    public TableInstance(Table table, int initialValue) {
        this(table, initialValue, null);
    }

    public TableInstance(Table table, int initialValue, Instance instance) {
        if (initialValue == REF_NULL_VALUE || table.elementType().equals(ValType.ExternRef)) {
            instance = null;
        } else if (table.elementType().equals(ValType.FuncRef) && instance != null) {
            FunctionReference reference = instance.functionReference(initialValue);
            initialValue = reference.index();
            instance = reference.instance();
        }
        this.table =
                new Table(
                        table.elementType(),
                        new TableLimits(
                                table.limits().min(),
                                table.limits().max(),
                                table.limits().shared()),
                        table.initialize());
        this.instances = new Instance[(int) table.limits().min()];
        Arrays.fill(instances, instance);
        refs = new int[(int) table.limits().min()];
        Arrays.fill(refs, initialValue);
    }

    public int size() {
        return refs.length;
    }

    public ValType elementType() {
        return table.elementType();
    }

    public TableLimits limits() {
        return table.limits();
    }

    public int grow(int size, int value, Instance instance) {
        var oldSize = refs.length;
        var targetSize = oldSize + size;
        if (size < 0 || size > limits().max() - oldSize || size > Integer.MAX_VALUE - oldSize) {
            return -1;
        }
        if (value == REF_NULL_VALUE || elementType().equals(ValType.ExternRef)) {
            instance = null;
        } else if (elementType().equals(ValType.FuncRef) && instance != null) {
            FunctionReference reference = instance.functionReference(value);
            value = reference.index();
            instance = reference.instance();
        }
        var newRefs = Arrays.copyOf(refs, targetSize);
        Arrays.fill(newRefs, oldSize, targetSize, value);
        var newInstances = Arrays.copyOf(instances, targetSize);
        Arrays.fill(newInstances, oldSize, targetSize, instance);
        refs = newRefs;
        instances = newInstances;
        table.limits().grow(size);
        return oldSize;
    }

    public int ref(int index) {
        if (index < 0 || index >= this.refs.length) {
            throw new ChicoryException("undefined element");
        }
        return this.refs[index];
    }

    public int requiredRef(int index) {
        int ref = ref(index);
        if (ref == REF_NULL_VALUE) {
            throw new ChicoryException("uninitialized element " + index);
        }
        return ref;
    }

    public void setRef(int index, int value, Instance instance) {
        if (index < 0 || index >= this.refs.length || index >= this.instances.length) {
            throw new UninstantiableException("out of bounds table access");
        }
        if (value == REF_NULL_VALUE || elementType().equals(ValType.ExternRef)) {
            instance = null;
        } else if (elementType().equals(ValType.FuncRef) && instance != null) {
            FunctionReference reference = instance.functionReference(value);
            value = reference.index();
            instance = reference.instance();
        }
        this.refs[index] = value;
        this.instances[index] = instance;
    }

    public Instance instance(int index) {
        return instances[index];
    }

    public void reset() {
        for (int i = 0; i < refs.length; i++) {
            this.refs[i] = REF_NULL_VALUE;
            this.instances[i] = null;
        }
    }
}

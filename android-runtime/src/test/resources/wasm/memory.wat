(module (memory $a (export "a") 1 2) (memory $b (export "b") 1 2)
 (export "alias" (memory $b)) (data (memory $b) (i32.const 0) "*")
 (func (export "read") (result i32) i32.const 0 i32.load8_u $b)
 (func (export "copy") i32.const 0 i32.const 0 i32.const 1 memory.copy $a $b))

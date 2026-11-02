(module (func $run (export "run") (param i32) (result i32) (local i32 externref)
 local.get 1 i32.eqz if else unreachable end
 local.get 2 ref.is_null if else unreachable end
 i32.const 7 local.set 1
 local.get 0 i32.eqz if (result i32) i32.const 42 else
 local.get 0 i32.const 1 i32.sub return_call $run end))

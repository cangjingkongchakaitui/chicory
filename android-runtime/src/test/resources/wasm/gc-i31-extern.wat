(module (table 1 externref)
(func (export "run") (result i32)
 i32.const 0 i32.const 42 ref.i31 extern.convert_any table.set 0
 i32.const 0 table.get 0 any.convert_extern ref.cast (ref i31) i31.get_s)
(func (export "equal") (result i32)
 i32.const 0 i32.const 42 ref.i31 extern.convert_any table.set 0
 i32.const 0 table.get 0 any.convert_extern ref.cast (ref i31) i32.const 42 ref.i31 ref.eq))
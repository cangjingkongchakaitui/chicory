(module
(type $f (func (param i32) (result i32)))
(tag $e (export "tag") (param i32))
(func $fail (export "fail") (type $f) local.get 0 throw $e)
(table (export "table") 1 funcref) (elem (i32.const 0) $fail))
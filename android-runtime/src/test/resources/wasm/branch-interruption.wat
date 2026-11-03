(module
  (func (export "branchIf") (loop i32.const 1 br_if 0))
  (func (export "branchTable") (param i32) (loop local.get 0 br_table 0 0))
  (func (export "value") (result i32) i32.const 42))

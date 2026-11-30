# Admin entry point: fail closed; the positive preflight result is required.
execute if function calleviva_map:preflight run function calleviva_map:build_checked

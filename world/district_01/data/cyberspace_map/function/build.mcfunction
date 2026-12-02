# Admin entry point: fail closed; the positive preflight result is required.
execute if function cyberspace_map:preflight run function cyberspace_map:build_checked

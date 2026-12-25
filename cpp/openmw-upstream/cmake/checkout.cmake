# Puts a clone at a commit with a clean tree: cmake -DSRC=<clone> -DCOMMIT=<sha> -P checkout.cmake
# ExternalProject only clones once: a build folder from before OPENMW_UPSTREAM_COMMIT moved still has the old commit (CMake
# 3.22 does not notice the new GIT_TAG, and there is no update step), and the patches would not apply to it.
execute_process(COMMAND git -C ${SRC} cat-file -e "${COMMIT}^{commit}" RESULT_VARIABLE missing OUTPUT_QUIET ERROR_QUIET)
if(missing)
    message(STATUS "fetching ${COMMIT}")
    execute_process(COMMAND git -C ${SRC} fetch --quiet origin RESULT_VARIABLE result)
    if(result)
        message(FATAL_ERROR "git fetch failed in ${SRC}")
    endif()
endif()
# --force and clean: a previous (possibly failed) patch run leaves the clone half patched
execute_process(COMMAND git -C ${SRC} checkout --quiet --force --detach ${COMMIT} RESULT_VARIABLE result)
if(result)
    message(FATAL_ERROR "git checkout ${COMMIT} failed in ${SRC}")
endif()
execute_process(COMMAND git -C ${SRC} clean -fdq RESULT_VARIABLE result)
if(result)
    message(FATAL_ERROR "git clean failed in ${SRC}")
endif()

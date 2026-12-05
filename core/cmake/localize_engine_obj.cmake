file(STRINGS "${RAW_RSP}" OBJ_LINES ENCODING UTF-8)
set(QUOTED_CONTENT "")
foreach(OBJ_LINE IN LISTS OBJ_LINES)
    if(NOT "${OBJ_LINE}" STREQUAL "")
        string(APPEND QUOTED_CONTENT "\"${OBJ_LINE}\"\n")
    endif()
endforeach()
file(WRITE "${QUOTED_RSP}" "${QUOTED_CONTENT}")

execute_process(
    COMMAND "${LD_LLD}" -r -o "${MERGED_O}" "@${QUOTED_RSP}"
    RESULT_VARIABLE MERGE_RES
)
if(NOT MERGE_RES EQUAL 0)
    message(FATAL_ERROR "Partial link (ld.lld -r) failed with code ${MERGE_RES}")
endif()

execute_process(
    COMMAND "${LLVM_OBJCOPY}" "--keep-global-symbol=${ENTRY_SYM}" "${MERGED_O}" "${LOCAL_O}"
    RESULT_VARIABLE COPY_RES
)
if(NOT COPY_RES EQUAL 0)
    message(FATAL_ERROR "llvm-objcopy localization failed with code ${COPY_RES}")
endif()

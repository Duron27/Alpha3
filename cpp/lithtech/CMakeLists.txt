cmake_minimum_required(VERSION 3.22.1)

project(lithtech-android)

include(ExternalProject)

# LithTech (Jupiter Ex) with No One Lives Forever 1 and 2 -- a PRIVATE build, not for release. It is built from the
# local lithtech checkout (LITHTECH_SOURCE_DIR) every time, so engine changes there go straight into the APK.
# The engine is liblithtech.so (SDL_main); each game's libraries are libnolf1_*.so / libnolf2_*.so, picked at run
# time by LITHTECH_LIB_PREFIX (see lithtech sdk/inc/ltandroidlib.h).

# mpg123 (the engine's OpenAL sound plays MP3 through it); installed into the vcpkg prefix like the other libraries
ExternalProject_Add(lithtech_mpg123
    PREFIX mpg123-prefix
    DEPENDS vcpkg
    URL https://www.mpg123.de/download/mpg123-1.32.10.tar.bz2
    URL_HASH SHA256=87b2c17fe0c979d3ef38eeceff6362b35b28ac8589fbf1854b5be75c9ab6557c
    DOWNLOAD_DIR ${download_dir}
    SOURCE_SUBDIR ports/cmake

    CONFIGURE_COMMAND ${wrapper_command} cmake <SOURCE_DIR>/ports/cmake
    ${VCPKG_CMAKE_CONFIGURE_OPTIONS}
    -DCMAKE_POLICY_VERSION_MINIMUM=3.5
    -DBUILD_PROGRAMS=OFF
    -DBUILD_LIBOUT123=OFF
    -DBUILD_SHARED_LIBS=ON

    BUILD_COMMAND ${wrapper_command} make -C <BINARY_DIR> -j${NPROC}
    INSTALL_COMMAND ${wrapper_command} make -C <BINARY_DIR> install
    COMMAND ${CMAKE_COMMAND} -E copy ${prefix}/lib/libmpg123.so ${jni_libs_dir}/
)

ExternalProject_Add(lithtech
    PREFIX lithtech-prefix
    DEPENDS vcpkg lithtech_mpg123
    SOURCE_DIR ${LITHTECH_SOURCE_DIR}
    BUILD_ALWAYS ON

    CONFIGURE_COMMAND ${wrapper_command} cmake <SOURCE_DIR>
    ${VCPKG_CMAKE_CONFIGURE_OPTIONS}
    -DCMAKE_POLICY_VERSION_MINIMUM=3.5
    -DCMAKE_PREFIX_PATH=${prefix}
    -DCMAKE_FIND_ROOT_PATH=${prefix}
    -DANDROID_ALLOW_UNDEFINED_SYMBOLS=ON
    -DBUILD_NOLF=ON
    -DBUILD_NOLF2=ON

    BUILD_COMMAND ${wrapper_command} make -C <BINARY_DIR> -j${NPROC}
        EXE_Lithtech ServerDir
        NOLF_ClientShellDLL NOLF_ClientRes NOLF_ObjectDLL
        NOLF2_ClientShellDLL NOLF2_ClientRes NOLF2_ObjectDLL NOLF2_ClientFXDLL
    INSTALL_COMMAND ${CMAKE_COMMAND} -E copy
        <BINARY_DIR>/runtime/client/liblithtech.so
        <BINARY_DIR>/libs/ServerDir/libServerDir.so
        <BINARY_DIR>/NOLF/ClientShellDLL/libnolf1_CShell.so
        <BINARY_DIR>/NOLF/ClientRes/libnolf1_CRes.so
        <BINARY_DIR>/NOLF/ObjectDLL/libnolf1_Object.so
        <BINARY_DIR>/NOLF2/ClientShellDLL/TO2/libnolf2_CShell.so
        <BINARY_DIR>/NOLF2/ClientRes/TO2/libnolf2_CRes.so
        <BINARY_DIR>/NOLF2/ObjectDLL/TO2/libnolf2_Object.so
        <BINARY_DIR>/NOLF2/ClientFxDLL/libnolf2_ClientFx.so
        ${jni_libs_dir}/
    USES_TERMINAL_BUILD ON
)

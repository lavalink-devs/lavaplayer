cmake_minimum_required(VERSION 3.10)
project(connector C)

if(${CMAKE_SYSTEM_NAME} STREQUAL "Windows")
	include_directories("$ENV{JAVA_HOME}/include/win32")
	set(SYSNAME "win")
elseif(${CMAKE_SYSTEM_NAME} STREQUAL "Linux")
	include_directories("$ENV{JAVA_HOME}/include/linux")
	set(SYSNAME "linux")
else()
	include_directories("$ENV{JAVA_HOME}/include/darwin")
	set(SYSNAME "darwin")
endif()

if ("${CMAKE_CXX_COMPILER_ID}" STREQUAL "MSVC")
	add_definitions(-Dinline=__inline)

	set(COMPILER_FLAGS "")
	set(COMPILER_FLAGS_DEBUG "/MTd")
	set(COMPILER_FLAGS_RELEASE "/Ox /MT")
elseif(${CMAKE_SYSTEM_NAME} MATCHES "Darwin")
	set(COMPILER_FLAGS "-fvisibility=hidden")
	set(COMPILER_FLAGS_DEBUG "-g")
	set(COMPILER_FLAGS_RELEASE "-O3 -DNDEBUG")
	set(CMAKE_SHARED_LINKER_FLAGS "${CMAKE_SHARED_LINKER_FLAGS} -Wl,-dead_strip")
else()
	set(COMPILER_FLAGS "-Wall -Wextra -Werror -Wno-unused-parameter -Wno-unused-function -fvisibility=hidden")
	set(COMPILER_FLAGS_DEBUG "-g")
	set(COMPILER_FLAGS_RELEASE "-O3 -DNDEBUG")
	# --exclude-libs,ALL is GNU ld only; lld (Windows cross, musl/Zig) does not support it
	if ("${CMAKE_C_COMPILER_ID}" STREQUAL "GNU")
		set(CMAKE_SHARED_LINKER_FLAGS "${CMAKE_SHARED_LINKER_FLAGS} -Wl,--gc-sections -Wl,--exclude-libs,ALL -Wl,--strip-all")
	else()
		set(CMAKE_SHARED_LINKER_FLAGS "${CMAKE_SHARED_LINKER_FLAGS} -Wl,--gc-sections -Wl,--strip-all")
	endif()
endif()

if(${CMAKE_SYSTEM_NAME} STREQUAL "Windows" AND NOT MSVC)
	# jni.h declares variadic JNICALL (__stdcall) functions, which 32-bit clang warns about
	set(COMPILER_FLAGS "${COMPILER_FLAGS} -Wno-ignored-attributes")
endif()

set(CMAKE_C_FLAGS_DEBUG "${COMPILER_FLAGS} ${COMPILER_FLAGS_DEBUG}")
set(CMAKE_C_FLAGS_RELEASE "${COMPILER_FLAGS} ${COMPILER_FLAGS_RELEASE}")
set(CMAKE_CXX_FLAGS_DEBUG "${COMPILER_FLAGS} ${COMPILER_FLAGS_DEBUG}")
set(CMAKE_CXX_FLAGS_RELEASE "${COMPILER_FLAGS} ${COMPILER_FLAGS_RELEASE}")

include_directories("$ENV{JAVA_HOME}/include/")

include_directories("${samplerate_SOURCE_DIR}/include")
include_directories("../fdk-aac/libAACdec/include")
include_directories("../fdk-aac/libSYS/include")

if (DEFINED ENV{DIST_DIR})
	set(CMAKE_LIBRARY_OUTPUT_DIRECTORY "$ENV{DIST_DIR}")
	set(CMAKE_RUNTIME_OUTPUT_DIRECTORY_RELEASE "$ENV{DIST_DIR}")
endif()

if(${CMAKE_SYSTEM_NAME} MATCHES "Darwin")
	add_library(connector SHARED samplerate.c fdk-aac.c vorbis.c opus.c mpg123.c)
else()
        add_library(connector SHARED samplerate.c fdk-aac.c vorbis.c opus.c mpg123.c ${SYSNAME}/statistics.c)
endif()

# All libraries are static targets from natives/CMakeLists.txt, vorbis includes libogg.
# opus and vorbis bring their include directories, mpg123's functions are declared in mpg123.c.
if(${CMAKE_SYSTEM_NAME} STREQUAL "Windows")
	# Output connector.dll, not libconnector.dll (MinGW adds lib prefix by default)
	set_target_properties(connector PROPERTIES PREFIX "")
	# Link the compiler runtime statically so connector.dll only depends on system dlls
	target_link_options(connector PRIVATE -static)
	if(CMAKE_SIZEOF_VOID_P EQUAL 4)
		# Export JNICALL (__stdcall) functions without @N decoration, the JVM looks them up undecorated
		target_link_options(connector PRIVATE -Wl,--kill-at)
	endif()
	# mpg123 uses PathIsRelativeW/PathIsUNCW/PathCombineW from shlwapi.dll
	target_link_libraries(connector samplerate fdk-aac vorbis Opus::opus libmpg123 shlwapi)
else()
	target_link_libraries(connector samplerate fdk-aac vorbis Opus::opus libmpg123)
endif()

cmake_minimum_required(VERSION 3.10)
project(lavaplayer-natives C)

# Stay on C17: GCC 15 defaults to C23, where glibc >= 2.38 headers redirect
# scanf/strtol to __isoc23_* symbols, which raises the required glibc to 2.38
set(CMAKE_C_STANDARD 17)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_C_EXTENSIONS ON)

# Sub-libraries must be static; connector overrides this with explicit SHARED.
set(BUILD_SHARED_LIBS OFF)

add_subdirectory(samplerate)
add_subdirectory(fdk-aac)
add_subdirectory(vorbis)
add_subdirectory(connector)

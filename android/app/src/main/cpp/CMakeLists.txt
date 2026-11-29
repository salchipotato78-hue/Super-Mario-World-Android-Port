cmake_minimum_required(VERSION 3.22)
project(smw C)

# Raíz del repo: el engine de SMW vive ahí, sin copias.
set(SMW_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../../../..")

# SDL2 se descarga en el workflow dentro de esta carpeta.
set(SDL_TEST OFF CACHE BOOL "" FORCE)
set(SDL_STATIC OFF CACHE BOOL "" FORCE)
set(SDL_SHARED ON CACHE BOOL "" FORCE)
add_subdirectory(SDL)

# Mismas fuentes que el Makefile de PC, menos el backend OpenGL (Android usa el renderer de SDL).
file(GLOB SMW_SOURCES CONFIGURE_DEPENDS
  "${SMW_ROOT}/smb1/*.c"
  "${SMW_ROOT}/smbll/*.c"
  "${SMW_ROOT}/src/*.c"
  "${SMW_ROOT}/src/snes/*.c")
list(FILTER SMW_SOURCES EXCLUDE REGEX ".*/src/(opengl|glsl_shader)\\.c$")

# La librería se llama "main" porque SDLActivity carga libmain.so.
add_library(main SHARED ${SMW_SOURCES} smw_android.c)

target_include_directories(main PRIVATE "${SMW_ROOT}")
target_compile_definitions(main PRIVATE
  SYSTEM_VOLUME_MIXER_AVAILABLE=0
  SMW_NO_OPENGL=1)
target_compile_options(main PRIVATE -fno-strict-aliasing -O2)
target_link_libraries(main PRIVATE SDL2 m)

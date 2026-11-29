/* Entrada nativa para Android: SDLActivity llama a SDL_main.
 * Cambia al directorio de datos de la app (smw_assets.dat, smw.ini y saves/)
 * y ejecuta el main del engine sin ROM: el motor usa smw_assets.dat, igual que en PC. */
#include <SDL.h>
#include <SDL_system.h>
#include <stdlib.h>
#include <sys/stat.h>
#include <unistd.h>

#undef main
int main(int argc, char **argv);

int SDL_main(int argc, char *argv[]) {
  (void)argc;
  (void)argv;
  const char *dir = SDL_AndroidGetExternalStoragePath();
  if (dir && chdir(dir) != 0)
    SDL_Log("No se pudo entrar a %s", dir);
  mkdir("saves", 0777);
  char *args[] = {"smw", NULL};
  return main(1, args);
}

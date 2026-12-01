#ifndef STORM_MSVC_COMPAT_H
#define STORM_MSVC_COMPAT_H

#if defined(_MSC_VER)
  #include <BaseTsd.h>
  #include <stdint.h>
  #include <string.h>
  #include <stdlib.h>

  #ifndef ssize_t
  typedef SSIZE_T ssize_t;
  #endif

  #ifndef strcasecmp
  #define strcasecmp _stricmp
  #endif
  #ifndef strncasecmp
  #define strncasecmp _strnicmp
  #endif
  #ifndef PATH_MAX
  #define PATH_MAX 260
  #endif

  #ifndef __attribute__
  #define __attribute__(x)
  #endif
#endif

#endif /* STORM_MSVC_COMPAT_H */

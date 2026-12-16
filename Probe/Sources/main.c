#include <3ds.h>
#include <reent.h>
#include <stdlib.h>
#include "plgldr.h"

#define HEADER_MAGIC 0x24584733
#define PROBE_STACK_SIZE 0x4000

// Minimal 3GX bootstrap adapted from the MIT-licensed CTRComposer template.
// This probe intentionally performs no game-memory reads or writes.

typedef struct {
    u32 magic;
    u32 version;
    u32 heapVA;
    u32 heapSize;
    u32 pluginSize;
    const char *pluginPathPA;
    u32 isDefaultPlugin;
    u32 reserved[25];
    u32 config[32];
} ProbePluginHeader;

static Handle probeThread;
static u8 probeStack[PROBE_STACK_SIZE] __attribute__((aligned(8)));
extern struct _reent *_impure_ptr;

void *__service_ptr = NULL;
extern char *fake_heap_start;
extern char *fake_heap_end;
extern u32 __ctru_heap;
extern u32 __ctru_linear_heap;
u32 __ctru_heap_size = 0;
u32 __ctru_linear_heap_size = 0;

void __system_allocateHeaps(ProbePluginHeader *header)
{
    __ctru_heap_size = header->heapSize;
    __ctru_heap = header->heapVA;
    fake_heap_start = (char *)__ctru_heap;
    fake_heap_end = fake_heap_start + __ctru_heap_size;
}

static void InitProbeThreadVars(void)
{
    volatile u32 *tv = (volatile u32 *)getThreadLocalStorage();
    tv[0] = 0x21545624;
    tv[1] = 0;
    tv[2] = (u32)_impure_ptr;
    tv[3] = 0;
    tv[4] = 0;
}

static void ProbeThread(void *arg)
{
    (void)arg;
    InitProbeThreadVars();
    (void)PLGLDR__DisplayMessage(
        "New Leaf Mobile",
        "3GX probe loaded for Welcome amiibo USA. No game memory was changed.");
    for (;;) svcSleepThread(1000000000LL);
}

void main(void)
{
    ProbePluginHeader *header = (ProbePluginHeader *)0x07000000;
    if (header->magic != HEADER_MAGIC) return;

    __system_allocateHeaps(header);
    if (R_FAILED(srvInit())) return;
    if (R_FAILED(plgLdrInit())) return;

    (void)svcCreateThread(&probeThread, ProbeThread, NULL,
        (u32 *)(probeStack + PROBE_STACK_SIZE), 30, -1);
}

/*
 * Copyright (c) 2026 Retro-reing <retro@nextwired.com>
 *
 * Clean-room POSIX/pthread counting semaphore implementation matching
 * the libretro-common rsemaphore.h interface for NP2 KAI | Re.
 */

#include <pthread.h>
#include <stdlib.h>

#include "rsemaphore.h"

struct ssem
{
    int value;
    pthread_mutex_t mutex;
    pthread_cond_t cond;
};

ssem_t *ssem_new(int value)
{
    ssem_t *sem = (ssem_t *)calloc(1, sizeof(*sem));
    if (!sem)
        return NULL;

    sem->value = value;

    if (pthread_mutex_init(&sem->mutex, NULL) != 0)
    {
        free(sem);
        return NULL;
    }

    if (pthread_cond_init(&sem->cond, NULL) != 0)
    {
        pthread_mutex_destroy(&sem->mutex);
        free(sem);
        return NULL;
    }

    return sem;
}

void ssem_free(ssem_t *semaphore)
{
    if (!semaphore)
        return;

    pthread_cond_destroy(&semaphore->cond);
    pthread_mutex_destroy(&semaphore->mutex);
    free(semaphore);
}

int ssem_get(ssem_t *semaphore)
{
    int val;
    if (!semaphore)
        return 0;

    pthread_mutex_lock(&semaphore->mutex);
    val = semaphore->value;
    pthread_mutex_unlock(&semaphore->mutex);
    return val;
}

void ssem_wait(ssem_t *semaphore)
{
    if (!semaphore)
        return;

    pthread_mutex_lock(&semaphore->mutex);
    while (semaphore->value <= 0)
        pthread_cond_wait(&semaphore->cond, &semaphore->mutex);
    semaphore->value--;
    pthread_mutex_unlock(&semaphore->mutex);
}

void ssem_signal(ssem_t *semaphore)
{
    if (!semaphore)
        return;

    pthread_mutex_lock(&semaphore->mutex);
    semaphore->value++;
    pthread_cond_signal(&semaphore->cond);
    pthread_mutex_unlock(&semaphore->mutex);
}

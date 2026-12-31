package com.studioguu.nenkanyarikuri.notice

import dagger.Binds
import dagger.Module
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class NoticeModule {
    @Binds
    abstract fun alarm(scheduler: PaydayNoticeScheduler): NoticeAlarm

    @Binds
    abstract fun poster(notifier: PaydayNotifier): NoticePoster

    @Binds
    abstract fun marks(prefs: PrefsNoticeMarks): NoticeMarks
}

/** For the receivers, which reach the graph through the application. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface NoticeEntryPoint {
    fun paydayNoticeService(): PaydayNoticeService
}

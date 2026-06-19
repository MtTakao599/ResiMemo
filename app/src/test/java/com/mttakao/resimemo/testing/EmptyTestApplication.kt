package com.mttakao.resimemo.testing

import android.app.Application

/**
 * Robolectric 用の空 Application。
 * [com.mttakao.resimemo.ResiMemoApplication] の onCreate で起動する DB 初期化コルーチンを避け、
 * テスト間の SQLite / 未処理例外の漏れを防ぐ。
 */
class EmptyTestApplication : Application()

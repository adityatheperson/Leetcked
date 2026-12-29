package com.leetcked.app.domain

interface LeetCodeSource {
    suspend fun lookupProfile(username: String): ProfileResult
    suspend fun recentSubmissions(username: String): SubmissionResult
}

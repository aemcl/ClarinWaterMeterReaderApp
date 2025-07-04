package com.example.watermeterreader.model

import kotlinx.coroutines.delay

class UserRepository {

    suspend fun fetchUserData(): UserData { //mock API call should be Firebase call
        delay(2000)
        return UserData("Angela", "aem", "Pob Norte", 912345678, "12345" )
    }
}
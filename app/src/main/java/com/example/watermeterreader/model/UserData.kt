package com.example.watermeterreader.model

import com.example.watermeterreader.model.Consumer

data class UserData(
    var name: String,
    var areaOffice: String,
    var mobileNumber: Int,
    var userID: String,
    var email: String
){
    constructor() : this("", "", 0, "", "")
}

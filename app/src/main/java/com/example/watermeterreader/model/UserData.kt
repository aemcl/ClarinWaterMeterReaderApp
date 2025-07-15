package com.example.watermeterreader.model

data class UserData(
    var name: String,
    var areaOffice: String,
    var mobileNumber: Int,
    var userID: String,
    var email: String
){
    constructor() : this("", "", 0, "", "")
}

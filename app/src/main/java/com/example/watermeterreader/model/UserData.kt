package com.example.watermeterreader.model

data class UserData(
    var pname: String,
    var barangay: String,
    var userID: String,
    var email: String
){
    constructor() : this("", "", "", "")
}

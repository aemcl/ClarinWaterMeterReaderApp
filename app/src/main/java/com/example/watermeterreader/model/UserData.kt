package com.example.watermeterreader.model

data class UserData(
    var pname: String,
    private val _barangay: String = "",
    var userID: String,
    var email: String
) {
    constructor() : this("", "", "", "")
    val barangay: String
        get() = _barangay.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    val rawBarangay: String
        get() = _barangay
}
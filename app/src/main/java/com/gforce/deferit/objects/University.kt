package com.gforce.deferit.objects

/**
 * Represents a university institution within the system.
 *
 * A university acts as a container for [Room]s and [User]s with administrative roles.
 *
 * @property universityID Unique identifier for the university.
 * @property name The display name of the university (e.g., "Grant MacEwan University").
 * @property rooms List of [Room] objects belonging to the university.
 * @property adminIds List of user IDs who have administrative control over this university.
 */
data class University (
    @get:JvmName("getUniversityID_prop")
    @set:JvmName("setUniversityID_prop")
    var universityID: String? = null,
    @get:JvmName("getName_prop")
    @set:JvmName("setName_prop")
    var name: String? = null,
    @get:JvmName("getRooms_prop")
    @set:JvmName("setRooms_prop")
    var rooms: ArrayList<Room>? = null,
    var adminIds: ArrayList<String>? = null
) {
    /** @return The university ID or an empty string. */
    fun getUniversityID(): String = universityID ?: ""
    
    /** @param id The new university ID. */
    fun setUniversityID(id: String) {
        universityID = id
    }

    /** @return The university name or an empty string. */
    fun getName(): String = name ?: ""
    
    /** @param uniName The new university name. */
    fun setName(uniName: String) {
        name = uniName
    }

    /** @param rooms A list of rooms to assign to this university. */
    fun setRooms(rooms: ArrayList<Room>) {
        if (this.rooms == null) {
            this.rooms = ArrayList()
        }
        this.rooms!!.addAll(rooms)
    }

    /** @param room A single room to add to the university's list. */
    @JvmName("addRoom1")
    fun addRoom(room: Room) {
        if (this.rooms == null) {
            this.rooms = ArrayList()
        }
        this.rooms!!.add(room)
    }

    /** @return The list of all rooms in the university. */
    @JvmName("getRooms1")
    fun getRooms(): ArrayList<Room> {
        if (this.rooms == null) {
            this.rooms = ArrayList()
        }
        return this.rooms!!
    }

    /** @param admins A list of administrator IDs. */
    fun setAdmins(admins: ArrayList<String>) {
        if (this.adminIds == null) {
            this.adminIds = ArrayList()
        }
        this.adminIds!!.addAll(admins)
    }

    /** @param admin A single administrator ID to add. */
    fun addAdmin(admin: String) {
        if (this.adminIds == null) {
            this.adminIds = ArrayList()
        }
        this.adminIds!!.add(admin)
    }

    /** @return The list of administrator IDs for this university. */
    fun getAdmins(): ArrayList<String> {
        if (this.adminIds == null) {
            this.adminIds = ArrayList()
        }
        return this.adminIds!!
    }
}

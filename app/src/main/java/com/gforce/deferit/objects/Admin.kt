package com.gforce.deferit.objects

import com.gforce.deferit.database.Database

/**
 * Singleton object providing administrative functions for university management.
 *
 * This object contains methods for creating universities, assigning proctors to rooms,
 * managing exam rooms, and retrieving academic statistics for users.
 */
object Admin {

    /**
     * Creates a new university record in the database.
     *
     * @param universityName The name of the university.
     * @param adminIds List of user IDs with administrative privileges for this university.
     * @param rooms Initial list of [Room]s belonging to the university.
     */
    suspend fun simpleCreateUniversity(universityName: String, adminIds: ArrayList<String>, rooms: ArrayList<Room>){
        val uni = University(name = universityName, adminIds = adminIds, rooms = rooms)
        Database.addUniversitySimple(uni)

    }

    /**
     * Assigns a proctor to a specific room within an admin's university.
     *
     * This method also sends an in-app notification to the assigned proctor.
     *
     * @param adminID ID of the administrator performing the assignment.
     * @param proctorID ID of the proctor being assigned.
     * @param roomID ID of the room where the proctor will be assigned.
     */
    suspend fun assignProctor(adminID: String, proctorID: String, roomID: String){

        val user = Database.getUserSimple(adminID) ?: return

        val uni = Database.getUniversitySimple(user.universityId!!) ?: return
        val rooms = uni.getRooms()
        for (room in rooms) {
            if (room.getRoomID() == roomID) {
                val exists = Database.userExistsSimple(proctorID) ?: return
                if (!exists) {
                    return
                }
                val proctor = Database.getUserSimple(proctorID) ?: return
                room.addProctor(proctor)
                uni.addRoom(room)
                Database.addUniversitySimple(uni)
                Database.addNotificationToDatabase(proctorID, Notification("New Room",
                    "You have been assigned a new room: $roomID",
                    "New",null))
                break
            }
        }

    }

    /**
     * Creates a new exam room within a university.
     *
     * @param roomName The unique name or ID for the new room.
     * @param universityID ID of the university. Defaults to "Grant MacEwan University".
     */
    suspend fun createRoom(roomName: String, universityID:
    String = "Grant MacEwan University"){
        val newRoom = Room()
        newRoom.setRoomID(roomName)
        val uni = Database.getUniversitySimple(universityID) ?: return
        uni.addRoom(newRoom)
        Database.addUniversitySimple(uni)

    }

    /**
     * Links an [Exam] to a specific [Room] within a university.
     *
     * @param roomID The ID of the target room.
     * @param exam The [Exam] object to add.
     * @param universityID ID of the university. Defaults to "Grant MacEwan University".
     */
    suspend fun addExamToRoom(
        roomID: String,
        exam: Exam,
        universityID: String = "Grant MacEwan University"
    ) {
        val uni = Database.getUniversitySimple(universityID) ?: return
        val room = uni.getRooms().find { it.getRoomID() == roomID } ?: return

        // Ensure the exam object is linked to this room
        exam.setRoomID(roomID)

        room.addExam(exam)
        Database.addUniversitySimple(uni)
    }

    /** @return The number of exams a specific user is currently involved in. */
    suspend fun getNumExamsUser(userId: String): Int{
        val user = Database.getUserSimple(userId) ?: return -1
        return user.getExams().size
    }

    /** @return The number of rooms a specific proctor is assigned to. */
    suspend fun getNumRoomsProctor(userId: String): Int{
        var num = 0
        val user = Database.getUserSimple(userId) ?: return -1;
        val uni = Database.getUniversitySimple(user.universityId!!) ?: return -1
        val rooms = uni.getRooms()

        for (room in rooms) {
            if (room.getProctors().any { it.uuid == user.uuid }) {
                num++
            }
        }
        return num
    }

    /** @return A list of all [Room]s a specific proctor is assigned to. */
    suspend fun getRoomsProctor(userId: String): ArrayList<Room>{
        var num = 0
        val user = Database.getUserSimple(userId) ?: return ArrayList();
        val uni = Database.getUniversitySimple(user.universityId!!) ?: return ArrayList();
        val rooms = uni.getRooms()
        val returnList = ArrayList<Room>()


        for (room in rooms) {
            if (room.getProctors().any { it.uuid == user.uuid }) {
                returnList.add(room)
            }
        }
        return returnList
    }


    /** @return The count of unique rooms where a specific student has exams. */
    suspend fun getNumRoomsStudent(userId: String): Int{
        var num = 0
        val user = Database.getUserSimple(userId) ?: return -1
        val examList  = user.getExams()

        val tempRooms = ArrayList<String>()


        for (exam in examList) {
            val roomId = exam.getRoomID()
            if (!tempRooms.contains(roomId)) {
                tempRooms.add(roomId)
                num++
            }

        }
        return num


    }

    /** @return A list of all [Room] objects associated with a student's exams. */
    suspend fun getRoomsStudent(userId: String): ArrayList<Room>{

        val tempRooms = ArrayList<Room>()
        val user = Database.getUserSimple(userId) ?: return tempRooms;
        val uni = Database.getUniversitySimple(user.universityId!!) ?: return tempRooms;
        val rooms = uni.getRooms()
        val examList  = user.getExams()


        for (exam in examList) {
            for (room in rooms) {
                if (room.getRoomID() == exam.getRoomID()) {
                    tempRooms.add(room)
                    break
                }
            }
        }

        return tempRooms


    }


}

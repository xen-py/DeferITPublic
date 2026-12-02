package com.gforce.deferit.objects

import com.gforce.deferit.database.Database
import com.gforce.deferit.database.User
import com.gforce.deferit.database.UserID

/**
 * Singleton object providing helper methods for Proctor-specific logic.
 *
 * This object manages proctor availability dates, student assignments,
 * and the logic for swapping exam assignments between proctors via notifications.
 */
object Proctor{

    /** @return The start date of a proctor's availability range. */
    suspend fun getStartDate(userId: String): String? {
        val date = Database.getStartDateSimple(userId)
        return date
    }

    /** @return The end date of a proctor's availability range. */
    suspend fun getEndDate(userId: String): String? {
        val date = Database.getEndDateSimple(userId)
        return date
    }

    /**
     * Assigns a student to a specific exam and updates their record in the database.
     *
     * @param userId The unique ID of the student.
     * @param exam The [Exam] object to assign.
     * @param room The [Room] where the exam takes place.
     */
    suspend fun assignStudentToExam(userId: String, exam: Exam, room: Room){
        if (Database.userExistsSimple(userId) == true) {
            val student = Database.getUserSimple(userId)!!
            student.addExam(exam)
            Database.updateUserSimple(userId, 11, student.getExams())
        }else{
            TODO("Notify user that user does not exist")
        }

    }

    /** Internal utility for exam assignment. */
    suspend fun assignToExam(userId: String, exam: Exam, room: Room){
        if (Database.userExistsSimple(userId) == true) {
            val student = Database.getUserSimple(userId)!!
            student.addExam(exam)
            Database.updateUserSimple(userId, 11, student.getExams())
        }else{
            TODO("Notify user that user does not exist")
        }

    }

    /**
     * Adds an exam to a specific room roster within a university.
     */
    suspend fun addExamToRoom(universityID: String = "Grant MacEwan University",
                              currentUser: User,
                              room: Room,
                              exam: Exam){
        val uni = Database.getUniversitySimple(universityID) ?: TODO("University does not exist")
        val roomList = uni.getRooms()
        if(roomList.contains(room)){
            val index = roomList.indexOf(room)
            room.addExam(exam)
            uni.getRooms()[index] = room
            Database.addUniversitySimple(uni)
        }else{
            TODO("Room does not exist")
        }

    }

    /**
     * Initiates a request to swap exam assignments with another proctor.
     *
     * @param userId ID of the requesting proctor.
     * @param exam The exam the requester wants to give away.
     * @param targetId ID of the proctor receiving the request.
     * @param targetExam The exam the requester wants to take.
     * @return `true` if the request was successfully sent.
     */
    suspend fun sendSwitchExamRequest(userId: String, exam: Exam, targetId: String, targetExam: Exam): Boolean{
        val user = Database.getUserSimple(userId)
        var username: String
        if (user == null){
            username = "Proctor"
        }else{
            username = user.getName()
        }
        return(
        Database.addNotificationToDatabase(targetId, Notification("Swap Request",
            "$username would like to swap exams: ${exam.getName()} on ${exam.getDate()} with your exam: ${targetExam.getName()} on ${targetExam.getDate()}",
            "New",
            arrayOf(user, exam, targetExam) ))

                )


    }

    /**
     * Processes an accepted swap request, updating both proctors' exam lists in the database.
     *
     * @param userId ID of the proctor who accepted the swap.
     * @param notifData Payload containing [User, OriginalExam, TargetExam].
     */
    suspend fun acceptSwitchRequest(userId: String, notifData: ArrayList<Any>){
        val user = Database.getUserSimple(userId)
        val valid = Database.userExistsSimple(userId)
        val original = notifData[0] as User
        val exam = notifData[1] as Exam
        val targetExam = notifData[2] as Exam
        if (valid == false|| user == null){
            TODO("User does not exist")
        }else{
            val userExams = user.getExams()
            val originalUserExams = original.getExams()
            userExams.remove(exam)
            originalUserExams.remove(targetExam)
            userExams.add(targetExam)
            originalUserExams.add(exam)
            Database.updateUserSimple(userId, 11, userExams)
            Database.updateUserSimple(UserID.getUserId(original.username!!), 11, originalUserExams)
            val notif1 = Notification("Swap Request",
                "${user.getName()} accepted your swap request: ${exam.getName()} on ${exam.getDate()} with ${targetExam.getName()} on ${targetExam.getDate()}",
                "New",
                exam)

            Database.addNotificationToDatabase(original.username!!,notif1)

        }
    }

    /**
     * Processes a rejected swap request and notifies the requester.
     */
    suspend fun rejectSwitchRequest(userId: String, notifData: ArrayList<Any>){
        val user = Database.getUserSimple(userId)
        var username: String
        val exam = notifData[1] as Exam
        val targetExam = notifData[2] as Exam
        val target = notifData[0] as? User
        val targetId = UserID.getUserId(target!!.username!!)
        if (user == null){
            username = "Proctor"
        }else{
            username = user.getName()
        }
        val notif = Notification("Swap Request",
            "$username denied your swap request: ${exam.getName()} on ${exam.getDate()} with ${targetExam.getName()} on ${targetExam.getDate()}",
            "New",
            exam)


        Database.addNotificationToDatabase(targetId,notif)


    }


    /** Retrieves the full list of exams assigned to a specific user. */
    suspend fun getExamsForUser(userId: String): ArrayList<Exam> {

        val user = Database.getUserSimple(userId)?:  return ArrayList()

        return (user.getExams());
    }






}

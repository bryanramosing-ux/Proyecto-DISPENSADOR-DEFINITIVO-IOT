package cl.marea.data

import android.content.Context
import cl.marea.domain.*
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import org.json.JSONArray

class Accounts(context: Context, emulatorHost: String = "") {
    val emulated = emulatorHost.isNotEmpty()
    private val firebase = if (emulated) {
        FirebaseApp.getApps(context).firstOrNull { it.name == "marea-emulator" }
            ?: FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setProjectId("demo-marea")
                    .setApplicationId("1:1234567890:android:1234567890abcdef")
                    .setApiKey("demo-api-key")
                    .build(),
                "marea-emulator"
            ).also {
                FirebaseAuth.getInstance(it).useEmulator(emulatorHost, 9099)
                FirebaseFirestore.getInstance(it).useEmulator(emulatorHost, 8080)
            }
    } else {
        FirebaseApp.getApps(context).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
    }
    private val auth = firebase?.let { FirebaseAuth.getInstance(it) }
    val uid get() = auth?.currentUser?.uid

    suspend fun enter(email: String, password: String, register: Boolean) {
        val service = checkNotNull(auth) { "Falta app/google-services.json. Puedes entrar a Simulación." }
        if (register) service.createUserWithEmailAndPassword(email, password).await()
        else service.signInWithEmailAndPassword(email, password).await()
    }

    fun journal(uid: String, evaluation: Boolean) =
        CloudJournal(FirebaseFirestore.getInstance(requireNotNull(firebase)), uid, evaluation)

    fun exit() { auth?.signOut() }
}
data class JournalSnapshot(
    val entries: List<Entry>,
    val fromCache: Boolean,
    val pendingWrites: Boolean
)

class CloudJournal(database: FirebaseFirestore, uid: String, evaluation: Boolean): Journal {
    private val collection = database.collection("users").document(uid)
        .collection(if (evaluation) "evaluationFeedings" else "feedings")

    val snapshots = callbackFlow {
        val listener = collection.orderBy("time", Query.Direction.DESCENDING).limit(100)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    close(error)
                } else if (snapshot != null) {
                    val rows = snapshot.documents.map {
                        Entry(it.id, it.getLong("time") ?: 0, (it.getLong("portions") ?: 0).toInt(),
                            it.getString("result").orEmpty())
                    }
                    trySend(JournalSnapshot(rows, snapshot.metadata.isFromCache, snapshot.metadata.hasPendingWrites()))
                }
            }
        awaitClose { listener.remove() }
    }

    override val entries = snapshots.map { it.entries }

    override suspend fun save(entry: Entry) {
        collection.document(entry.id)
            .set(mapOf("time" to entry.time, "portions" to entry.portions, "result" to entry.result))
            .await()
    }
}
class DemoJournal(context: Context): Journal {
    private val prefs = context.getSharedPreferences("demo-journal",Context.MODE_PRIVATE)
    private val list = MutableStateFlow(read())
    override val entries = list.asStateFlow()
    private fun read(): List<Entry> {
        val rows = JSONArray(prefs.getString("entries","[]"))
        return (0 until rows.length()).map { val r = rows.getJSONArray(it); Entry(r.getString(0),r.getLong(1),r.getInt(2),r.getString(3)) }
    }
    override suspend fun save(entry: Entry) {
        val rows = (listOf(entry) + list.value.filter { it.id != entry.id }).sortedByDescending { it.time }.take(100)
        val json = JSONArray()
        rows.forEach { json.put(JSONArray(listOf(it.id,it.time,it.portions,it.result))) }
        prefs.edit().putString("entries",json.toString()).apply()
        list.value = rows
    }
}

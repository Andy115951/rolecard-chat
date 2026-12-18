package app.nicecard.tavern

// Each archive or restore operation has its own opportunity to undo.
class ChatArchiveMove<Id : Any>(val chatIds: Set<Id>, val archived: Boolean)

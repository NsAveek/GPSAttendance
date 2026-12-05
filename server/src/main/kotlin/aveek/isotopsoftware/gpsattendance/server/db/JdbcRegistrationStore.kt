package aveek.isotopsoftware.gpsattendance.server.db

import aveek.isotopsoftware.gpsattendance.server.auth.Invite
import aveek.isotopsoftware.gpsattendance.server.auth.MemberRole
import aveek.isotopsoftware.gpsattendance.server.auth.NewMemberWriter
import aveek.isotopsoftware.gpsattendance.server.auth.RegistrationStore
import java.sql.Connection
import javax.sql.DataSource

class JdbcRegistrationStore(private val dataSource: DataSource) : RegistrationStore {

    override suspend fun <T> withUsableInvite(
        codeHash: String,
        email: String,
        join: suspend (Invite, NewMemberWriter) -> T,
    ): T? = dataSource.inTransaction { connection ->
        val invite = connection.lockUsableInvite(codeHash, email) ?: return@inTransaction null
        join(invite, NewMemberWriter { userId, fullName, used -> connection.addMember(userId, fullName, used) })
    }

    private fun Connection.lockUsableInvite(codeHash: String, email: String): Invite? =
        prepareStatement(
            """
            select id::text, org_id::text, role::text
            from app.invites
            where code_hash = ?
              and revoked_at is null
              and expires_at > now()
              and used_count < max_uses
              and (email is null or email = ?)
            for update
            """.trimIndent(),
        ).use { statement ->
            statement.setString(1, codeHash)
            statement.setString(2, email)
            statement.executeQuery().use { row ->
                if (!row.next()) return null
                Invite(id = row.getString(1), organizationId = row.getString(2), role = memberRole(row.getString(3)))
            }
        }

    private fun Connection.addMember(userId: String, fullName: String, invite: Invite) {
        prepareStatement(
            """
            insert into app.profiles (user_id, full_name) values (?::uuid, ?)
            on conflict (user_id) do update set full_name = excluded.full_name
            """.trimIndent(),
        ).use { statement ->
            statement.setString(1, userId)
            statement.setString(2, fullName)
            statement.executeUpdate()
        }
        prepareStatement(
            "insert into app.memberships (org_id, user_id, role, invite_id) values (?::uuid, ?::uuid, ?::app.member_role, ?::uuid)",
        ).use { statement ->
            statement.setString(1, invite.organizationId)
            statement.setString(2, userId)
            statement.setString(3, invite.role.name.lowercase())
            statement.setString(4, invite.id)
            statement.executeUpdate()
        }
        prepareStatement("update app.invites set used_count = used_count + 1 where id = ?::uuid").use { statement ->
            statement.setString(1, invite.id)
            statement.executeUpdate()
        }
    }
}

internal fun memberRole(value: String): MemberRole = MemberRole.valueOf(value.uppercase())

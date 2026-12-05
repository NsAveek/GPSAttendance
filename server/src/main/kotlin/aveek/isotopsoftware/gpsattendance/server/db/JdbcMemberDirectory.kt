package aveek.isotopsoftware.gpsattendance.server.db

import aveek.isotopsoftware.gpsattendance.server.auth.MemberDirectory
import aveek.isotopsoftware.gpsattendance.server.auth.Membership
import javax.sql.DataSource

class JdbcMemberDirectory(private val dataSource: DataSource) : MemberDirectory {

    override suspend fun activeMembership(userId: String): Membership? = dataSource.withConnection { connection ->
        connection.prepareStatement(
            """
            select p.full_name, o.id::text, o.name, m.role::text
            from app.memberships m
            join app.organizations o on o.id = m.org_id
            join app.profiles p on p.user_id = m.user_id
            where m.user_id = ?::uuid and m.status = 'active'
            order by m.joined_at
            limit 1
            """.trimIndent(),
        ).use { statement ->
            statement.setString(1, userId)
            statement.executeQuery().use { row ->
                if (!row.next()) return@withConnection null
                Membership(
                    userId = userId,
                    fullName = row.getString(1),
                    organizationId = row.getString(2),
                    organizationName = row.getString(3),
                    role = memberRole(row.getString(4)),
                )
            }
        }
    }
}

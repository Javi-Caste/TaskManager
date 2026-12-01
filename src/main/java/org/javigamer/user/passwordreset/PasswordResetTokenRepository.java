package org.javigamer.user.passwordreset;

import java.util.List;
import java.util.Optional;

import org.javigamer.user.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Consultas necesarias para localizar y revocar enlaces de recuperación.
 */
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    List<PasswordResetToken> findAllByUserAccountAndUsedAtIsNull(UserAccount userAccount);
}

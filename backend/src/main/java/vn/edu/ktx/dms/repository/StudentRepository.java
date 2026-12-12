package vn.edu.ktx.dms.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.edu.ktx.dms.domain.Student;

import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {

    Optional<Student> findByAccountId(Long accountId);

    boolean existsByAccountId(Long accountId);

    boolean existsByStudentCodeIgnoreCase(String studentCode);

    java.util.Optional<Student> findByStudentCodeIgnoreCase(String studentCode);

    boolean existsByStudentCodeIgnoreCaseAndIdNot(String studentCode, Long id);

    @Query("select s from Student s left join fetch s.account order by s.studentCode")
    java.util.List<Student> findAllWithAccount();

    @Query("select s from Student s left join fetch s.account where s.id = :id")
    Optional<Student> findDetailById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Student s where s.id = :id")
    Optional<Student> findByIdForUpdate(@Param("id") Long id);
}

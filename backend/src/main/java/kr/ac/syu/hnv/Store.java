package kr.ac.syu.hnv;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public class Store {
    @PersistenceContext EntityManager em;
    public EntityManager em() { return em; }
    public <T> T find(Class<T> type, long id) { return em.find(type,id); }
    public <T> T lock(Class<T> type, long id) { return em.find(type,id,LockModeType.PESSIMISTIC_WRITE); }
    public <T> T save(T value) { em.persist(value); return value; }
    public void flush() { em.flush(); }
    public <T> List<T> all(Class<T> type, String entity) {
        return em.createQuery("select e from "+entity+" e",type).getResultList();
    }
    public Model.AdminAccount account(String loginId) {
        return em.createQuery("select a from AdminAccount a where a.loginId=:login",Model.AdminAccount.class)
            // Database collations may equate case/accent variants; authentication does not.
            .setParameter("login",loginId).getResultStream().filter(a->a.loginId.equals(loginId)).findFirst().orElse(null);
    }
}

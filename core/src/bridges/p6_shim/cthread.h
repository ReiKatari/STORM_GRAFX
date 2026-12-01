#ifndef CTHREAD_H_INCLUDED
#define CTHREAD_H_INCLUDED

#include <atomic>
#include <thread>

class cThread {
protected:
    std::atomic<bool> cancel_flag_{false};

public:
    cThread() = default;
    virtual ~cThread() = default;

    virtual void OnThread(void* inst) = 0;

    bool BeginThread(void*) {
        cancel_flag_.store(false);
        return true;
    }

    void Cancel() { cancel_flag_.store(true); }
    bool IsCancel() const { return cancel_flag_.load(); }
    void Waiting() {}
    static void yield() { std::this_thread::yield(); }
};

#endif /* CTHREAD_H_INCLUDED */
